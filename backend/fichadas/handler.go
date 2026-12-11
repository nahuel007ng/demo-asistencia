package fichadas

import (
	"bytes"
	"context"
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"math/big"
	"mime"
	"net/http"
	"regexp"
	"strconv"
	"strings"
	"time"
)

var ErrNotFound = errors.New("event not found")
var ErrWindowClaimed = errors.New("QR window already claimed")
var eventIDPattern = regexp.MustCompile(`^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$`)
var keyIDPattern = regexp.MustCompile(`^[A-Za-z0-9_-]{1,128}$`)
var utcDate = regexp.MustCompile(`^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(\.[0-9]{1,9})?Z$`)

type Agent struct {
	ID      string
	Enabled bool
}

type Installation struct {
	AgentID   string
	PublicKey *ecdsa.PublicKey
	Enabled   bool
}

type Event struct {
	Audience   string    `json:"aud"`
	EventID    string    `json:"event_id"`
	Action     string    `json:"action"`
	CapturedAt time.Time `json:"captured_at"`
	Evidence   Evidence  `json:"evidence"`
}

type Window struct {
	Start time.Time `json:"start"`
	End   time.Time `json:"end"`
}

type Receipt struct {
	EventID    string    `json:"event_id"`
	Decision   string    `json:"decision"`
	ReceivedAt time.Time `json:"received_at"`
	Mode       string    `json:"modo_validacion,omitempty"`
	Window     *Window   `json:"kiosk_window_utc,omitempty"`
	CheckinID  string    `json:"checkin_id,omitempty"`
	Reason     string    `json:"reason,omitempty"`
}

type Record struct {
	Receipt                          Receipt
	AgentID, InstallationKey, Action string
	KioskID, SiteID, QRKey, BLEKey   string
	QRStep, BLEStep                  int64
	CapturedAt                       time.Time
	Digest                           [32]byte
}

func (r Record) ClaimsWindow() bool { return r.Receipt.Decision != "rechazada" && r.KioskID != "" }

// Store.Save returns the existing record for the same agent and event ID.
// It reserves the employee/kiosk/window and records confirmation atomically.
type Store interface {
	Get(context.Context, string, string) (Record, error)
	Save(context.Context, Record) (Record, error)
}

// Handler uses the host application's session verifier and credential registries.
// RateLimit(false) checks admission; RateLimit(true) charges an invalid request.
type Handler struct {
	Audience     string
	Clock        func() time.Time
	Authenticate func(context.Context, string) (Agent, error)
	Installation func(context.Context, string) (Installation, error)
	KioskKey     func(context.Context, string, int64) (KioskKey, error)
	RateLimit    func(context.Context, string, string, bool) (time.Duration, error)
	Store        Store
}

func (h *Handler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Cache-Control", "no-store")
	w.Header().Set("Content-Type", "application/json")
	root := r.URL.Path == "/v1/fichadas"
	id := strings.TrimPrefix(r.URL.Path, "/v1/fichadas/")
	if !root && (!strings.HasPrefix(r.URL.Path, "/v1/fichadas/") || !eventIDPattern.MatchString(id)) {
		problem(w, 404, "evento_no_encontrado")
		return
	}
	if (root && r.Method != "POST") || (!root && r.Method != "GET") {
		if root {
			w.Header().Set("Allow", "POST")
		} else {
			w.Header().Set("Allow", "GET")
		}
		problem(w, 405, "metodo_no_admitido")
		return
	}
	if h.Authenticate == nil || h.Installation == nil || h.KioskKey == nil || h.Store == nil || h.RateLimit == nil || h.Audience == "" {
		problem(w, 503, "servicio_no_disponible")
		return
	}
	received := time.Now().UTC()
	if h.Clock != nil {
		received = h.Clock().UTC()
	}
	scheme, token, _ := strings.Cut(r.Header.Get("Authorization"), " ")
	if !strings.EqualFold(scheme, "Bearer") || token == "" || strings.ContainsAny(token, " \t\r\n") {
		unauthorized(w)
		return
	}
	ctx := r.Context()
	agent, err := h.Authenticate(ctx, token)
	if errors.Is(err, ErrUnavailableIdentity) {
		unauthorized(w)
		return
	}
	if err != nil {
		problem(w, 503, "servicio_no_disponible")
		return
	}
	if agent.ID == "" {
		unauthorized(w)
		return
	}
	if root {
		h.post(w, r, agent, received)
		return
	}
	if !agent.Enabled {
		problem(w, 403, "agente_inhabilitado")
		return
	}
	record, err := h.Store.Get(ctx, agent.ID, id)
	switch {
	case errors.Is(err, ErrNotFound):
		problem(w, 404, "evento_no_encontrado")
	case err != nil:
		problem(w, 503, "servicio_no_disponible")
	default:
		respond(w, 200, record.Receipt)
	}
}

func (h *Handler) post(w http.ResponseWriter, r *http.Request, agent Agent, received time.Time) {
	ctx := r.Context()
	if h.limited(ctx, w, agent.ID, "", false) {
		return
	}
	mediaType, _, err := mime.ParseMediaType(r.Header.Get("Content-Type"))
	if err != nil || mediaType != "application/json" {
		problem(w, 415, "contenido_no_admitido")
		return
	}
	body, err := io.ReadAll(http.MaxBytesReader(w, r.Body, 8192))
	if err != nil {
		problem(w, 400, "solicitud_invalida")
		return
	}
	jws, ok := parseEnvelope(body)
	if !ok {
		if !h.limited(ctx, w, agent.ID, "", true) {
			problem(w, 400, "solicitud_invalida")
		}
		return
	}
	installation, err := h.Installation(ctx, jws.kid)
	if err != nil && !errors.Is(err, ErrUnavailableIdentity) {
		problem(w, 503, "servicio_no_disponible")
		return
	}
	if err != nil || installation.AgentID != agent.ID || !jws.verify(installation.PublicKey) {
		if !h.limited(ctx, w, agent.ID, "", true) {
			problem(w, 403, "firma_o_instalacion_invalida")
		}
		return
	}
	event, ok := parseEvent(jws.payload, h.Audience)
	if !ok {
		if !h.limited(ctx, w, agent.ID, jws.kid, true) {
			problem(w, 400, "evento_invalido")
		}
		return
	}
	digest := jws.digest
	current, err := h.Store.Get(ctx, agent.ID, event.EventID)
	if err == nil {
		replyRecord(w, current, digest)
		return
	}
	if !errors.Is(err, ErrNotFound) {
		problem(w, 503, "servicio_no_disponible")
		return
	}
	if !agent.Enabled || !installation.Enabled {
		problem(w, 403, "agente_o_instalacion_inhabilitados")
		return
	}
	if h.limited(ctx, w, agent.ID, jws.kid, false) {
		return
	}
	windows, err := validateEvidence(event.Evidence, func(kiosk string, step int64) (KioskKey, error) {
		return h.KioskKey(ctx, kiosk, step)
	})
	if err != nil && !errors.Is(err, errEvidence) && !errors.Is(err, ErrUnavailableIdentity) {
		problem(w, 503, "servicio_no_disponible")
		return
	}
	receipt := Receipt{EventID: event.EventID, ReceivedAt: received, Decision: "rechazada", Reason: "evidencia_invalida"}
	if err == nil {
		if windows.SiteID == "" {
			problem(w, 503, "servicio_no_disponible")
			return
		}
		decide(&receipt, windows, event.CapturedAt)
	}
	if receipt.Decision == "rechazada" && h.limited(ctx, w, agent.ID, jws.kid, true) {
		return
	}
	if receipt.Decision == "aceptada" || receipt.Decision == "aceptada_con_observacion" {
		id, err := newUUID()
		if err != nil {
			problem(w, 503, "servicio_no_disponible")
			return
		}
		receipt.CheckinID = id
	}
	record, err := h.Store.Save(ctx, Record{
		Receipt: receipt, AgentID: agent.ID, InstallationKey: jws.kid, Action: event.Action,
		KioskID: windows.Kiosk, SiteID: windows.SiteID, QRKey: windows.KeyID, BLEKey: windows.BLEKeyID,
		QRStep: windows.QR, BLEStep: windows.BLE, CapturedAt: event.CapturedAt, Digest: digest,
	})
	switch {
	case errors.Is(err, ErrWindowClaimed):
		problem(w, 409, "ventana_ya_registrada")
	case err != nil:
		problem(w, 503, "servicio_no_disponible")
	default:
		replyRecord(w, record, digest)
	}
}

func (h *Handler) limited(ctx context.Context, w http.ResponseWriter, agent, key string, charge bool) bool {
	delay, err := h.RateLimit(ctx, agent, key, charge)
	if err != nil {
		problem(w, 503, "servicio_no_disponible")
		return true
	}
	if delay <= 0 {
		return false
	}
	w.Header().Set("Retry-After", strconv.FormatInt(int64((delay-1)/time.Second)+1, 10))
	problem(w, 429, "demasiados_intentos")
	return true
}

func decide(r *Receipt, windows evidenceWindows, captured time.Time) {
	first := time.Unix(min(windows.QR, windows.BLE)*15, 0).UTC()
	last := time.Unix(max(windows.QR, windows.BLE)*15, 0).UTC()
	lastEnd := last.Add(15 * time.Second)
	r.Window = &Window{Start: last, End: lastEnd}
	if r.ReceivedAt.Before(last.Add(-2 * time.Second)) {
		r.Reason = "evidencia_futura"
		return
	}
	if r.ReceivedAt.Before(first.Add(30 * time.Second)) {
		r.Mode, r.Decision, r.Reason = "online", "aceptada", ""
		return
	}
	r.Mode = "diferida"
	if r.ReceivedAt.After(time.Unix((windows.QR+1)*15, 0).Add(72 * time.Hour)) {
		r.Reason = "evidencia_vencida"
		return
	}
	distance := max(last.Sub(captured), captured.Sub(lastEnd))
	switch {
	case distance > time.Hour:
		r.Decision, r.Reason = "en_revision", "desfase_requiere_revision"
	case distance > 5*time.Minute:
		r.Decision, r.Reason = "aceptada_con_observacion", "desfase_horario"
	default:
		r.Decision, r.Reason = "aceptada", ""
	}
}

type envelope struct {
	kid       string
	payload   []byte
	digest    [32]byte
	signature []byte
}

func parseEnvelope(body []byte) (envelope, bool) {
	fields := object(body, "jws")
	var raw string
	if json.Unmarshal(fields["jws"], &raw) != nil {
		return envelope{}, false
	}
	parts := strings.Split(raw, ".")
	if len(parts) != 3 {
		return envelope{}, false
	}
	headerBytes, err := base64.RawURLEncoding.Strict().DecodeString(parts[0])
	if err != nil || base64.RawURLEncoding.EncodeToString(headerBytes) != parts[0] {
		return envelope{}, false
	}
	header := object(headerBytes, "kid", "typ", "alg")
	if header == nil {
		return envelope{}, false
	}
	var kid, typ, alg string
	if json.Unmarshal(header["kid"], &kid) != nil || !keyIDPattern.MatchString(kid) ||
		json.Unmarshal(header["alg"], &alg) != nil || alg != "ES256" ||
		json.Unmarshal(header["typ"], &typ) != nil || typ != "asistencia.fichada.v1" {
		return envelope{}, false
	}
	payload, err := base64.RawURLEncoding.Strict().DecodeString(parts[1])
	signature, signatureOK := decode(parts[2], 64)
	if err != nil || !signatureOK || base64.RawURLEncoding.EncodeToString(payload) != parts[1] {
		return envelope{}, false
	}
	return envelope{kid: kid, payload: payload, signature: signature, digest: sha256.Sum256([]byte(parts[0] + "." + parts[1]))}, true
}

func (e envelope) verify(key *ecdsa.PublicKey) bool {
	return key != nil && key.Curve == elliptic.P256() && key.X != nil && key.Y != nil &&
		ecdsa.Verify(key, e.digest[:], new(big.Int).SetBytes(e.signature[:32]), new(big.Int).SetBytes(e.signature[32:]))
}

func parseEvent(payload []byte, audience string) (Event, bool) {
	fields := object(payload, "aud", "event_id", "action", "captured_at", "evidence")
	evidence := object(fields["evidence"], "qr", "ble_code", "qr_elapsed_ms", "ble_elapsed_ms")
	if evidence == nil {
		return Event{}, false
	}
	var event Event
	var date string
	if json.Unmarshal(payload, &event) != nil || json.Unmarshal(fields["captured_at"], &date) != nil ||
		!utcDate.MatchString(date) || event.CapturedAt.Year() < 1970 ||
		event.Audience != audience || !eventIDPattern.MatchString(event.EventID) ||
		(event.Action != "entrada" && event.Action != "salida") {
		return Event{}, false
	}
	return event, true
}

func object(data []byte, keys ...string) map[string]json.RawMessage {
	decoder := json.NewDecoder(bytes.NewReader(data))
	first, err := decoder.Token()
	if err != nil || first != json.Delim('{') {
		return nil
	}
	fields := make(map[string]json.RawMessage, len(keys))
	for decoder.More() {
		token, err := decoder.Token()
		key, ok := token.(string)
		if err != nil || !ok || !contains(keys, key) || fields[key] != nil {
			return nil
		}
		var value json.RawMessage
		if decoder.Decode(&value) != nil || bytes.Equal(value, []byte("null")) {
			return nil
		}
		fields[key] = value
	}
	_, err = decoder.Token()
	if err != nil || len(fields) != len(keys) {
		return nil
	}
	if _, err = decoder.Token(); err != io.EOF {
		return nil
	}
	return fields
}

func contains(keys []string, key string) bool {
	for _, allowed := range keys {
		if allowed == key {
			return true
		}
	}
	return false
}

func newUUID() (string, error) {
	var b [16]byte
	if _, err := rand.Read(b[:]); err != nil {
		return "", err
	}
	b[6] = (b[6] & 0x0f) | 0x40
	b[8] = (b[8] & 0x3f) | 0x80
	return fmt.Sprintf("%x-%x-%x-%x-%x", b[:4], b[4:6], b[6:8], b[8:10], b[10:]), nil
}

func replyRecord(w http.ResponseWriter, record Record, digest [32]byte) {
	if record.Digest != digest {
		problem(w, 409, "id_evento_en_conflicto")
		return
	}
	status := 201
	switch record.Receipt.Decision {
	case "en_revision":
		status = 202
	case "rechazada":
		status = 422
	}
	respond(w, status, record.Receipt)
}

func unauthorized(w http.ResponseWriter) {
	w.Header().Set("WWW-Authenticate", "Bearer")
	problem(w, 401, "sesion_invalida")
}

func problem(w http.ResponseWriter, status int, code string) {
	respond(w, status, map[string]string{"code": code})
}

func respond(w http.ResponseWriter, status int, data any) {
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(data)
}
