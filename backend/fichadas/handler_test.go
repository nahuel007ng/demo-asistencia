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
	"net/http"
	"net/http/httptest"
	"strings"
	"sync"
	"testing"
	"time"
)

const eventID = "b6eb25e1-3c18-4f88-b433-3e9ef817812a"
const otherEventID = "b6eb25e1-3c18-4f88-b433-3e9ef817812b"

func TestSignedEventRetriesAndConcurrentDuplicate(t *testing.T) {
	h, event, private, now, store := testHandler(t)
	first := signedRequest(t, event, private)
	if got := request(h, "employee", first); got.Code != 201 || !strings.Contains(got.Body.String(), "checkin_id") {
		t.Fatalf("first = %d %s", got.Code, got.Body)
	}
	*now = now.Add(73 * time.Hour)
	if got := request(h, "renewed", first); got.Code != 201 {
		t.Fatalf("retry = %d %s", got.Code, got.Body)
	}
	event.Action = "salida"
	if got := request(h, "employee", signedRequest(t, event, private)); got.Code != 409 {
		t.Fatalf("changed event = %d", got.Code)
	}
	if got := request(h, "another", first); got.Code != 403 {
		t.Fatalf("owner = %d", got.Code)
	}
	*now = event.CapturedAt
	event.EventID = otherEventID
	if got := request(h, "employee", signedRequest(t, event, private)); got.Code != 409 {
		t.Fatalf("duplicate window = %d", got.Code)
	}
	if len(store.events) != 1 {
		t.Fatalf("stored %d", len(store.events))
	}

	h, event, private, _, store = testHandler(t)
	left := signedRequest(t, event, private)
	event.EventID = otherEventID
	right := signedRequest(t, event, private)
	results := make(chan int, 2)
	go func() { results <- request(h, "employee", left).Code }()
	go func() { results <- request(h, "renewed", right).Code }()
	a, b := <-results, <-results
	if a+b != 201+409 || len(store.events) != 1 {
		t.Fatalf("concurrent = %d/%d events=%d", a, b, len(store.events))
	}
}

func TestTemporalBoundaries(t *testing.T) {
	v := fixture(t)
	start := time.Unix(v.Window*15, 0).UTC()
	end := start.Add(15 * time.Second)
	for _, c := range []struct {
		name         string
		at, captured time.Time
		status       int
		decision     string
	}{
		{"too early", start.Add(-2*time.Second - time.Nanosecond), start, 422, "rechazada"},
		{"clock allowance", start.Add(-2 * time.Second), start, 201, "aceptada"},
		{"last online", end.Add(15*time.Second - time.Nanosecond), start, 201, "online"},
		{"first deferred", end.Add(15 * time.Second), start, 201, "diferida"},
		{"last deferred", end.Add(72 * time.Hour), start, 201, "aceptada"},
		{"expired", end.Add(72*time.Hour + time.Nanosecond), start, 422, "rechazada"},
		{"5 minutes", end.Add(time.Hour), end.Add(5 * time.Minute), 201, "aceptada"},
		{"over 5 minutes", end.Add(time.Hour), end.Add(5*time.Minute + time.Millisecond), 201, "aceptada_con_observacion"},
		{"60 minutes", end.Add(time.Hour), end.Add(time.Hour), 201, "aceptada_con_observacion"},
		{"over 60 minutes", end.Add(time.Hour), end.Add(time.Hour + time.Millisecond), 202, "en_revision"},
	} {
		t.Run(c.name, func(t *testing.T) {
			h, event, private, now, _ := testHandler(t)
			*now, event.CapturedAt = c.at, c.captured
			got := request(h, "employee", signedRequest(t, event, private))
			if got.Code != c.status || !strings.Contains(got.Body.String(), c.decision) {
				t.Fatalf("status=%d body=%s", got.Code, got.Body)
			}
			if got.Code == 202 && strings.Contains(got.Body.String(), "checkin_id") {
				t.Fatal(got.Body)
			}
		})
	}
}

func TestRejectsTamperedSignatureAndRevokedKey(t *testing.T) {
	h, event, private, _, store := testHandler(t)
	other, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	if err != nil {
		t.Fatal(err)
	}
	if got := request(h, "employee", signedRequest(t, event, other)); got.Code != 403 {
		t.Fatalf("signature = %d", got.Code)
	}
	key := h.Installation
	h.Installation = func(ctx context.Context, id string) (Installation, error) {
		value, err := key(ctx, id)
		value.Enabled = false
		return value, err
	}
	if got := request(h, "employee", signedRequest(t, event, private)); got.Code != 403 || len(store.events) != 0 {
		t.Fatalf("revoked = %d", got.Code)
	}
}

func TestTheSameWindowCanBeUsedByDifferentAgents(t *testing.T) {
	h, event, firstKey, _, store := testHandler(t)
	secondKey, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	if err != nil {
		t.Fatal(err)
	}
	original := h.Installation
	h.Installation = func(ctx context.Context, id string) (Installation, error) {
		if id == "second-device" {
			return Installation{AgentID: "agent-2", Enabled: true, PublicKey: &secondKey.PublicKey}, nil
		}
		return original(ctx, id)
	}
	if got := request(h, "employee", signedRequest(t, event, firstKey)); got.Code != 201 {
		t.Fatal(got.Code, got.Body.String())
	}
	get := httptest.NewRequest("GET", "/v1/fichadas/"+event.EventID, nil)
	get.Header.Set("Authorization", "Bearer another")
	result := httptest.NewRecorder()
	h.ServeHTTP(result, get)
	if result.Code != 404 {
		t.Fatal(result.Code, result.Body.String())
	}
	second := signedRequestForKey(t, event, secondKey, "second-device")
	if got := request(h, "another", second); got.Code != 201 || len(store.events) != 2 {
		t.Fatal(got.Code, got.Body.String())
	}
	result = httptest.NewRecorder()
	h.ServeHTTP(result, get)
	if result.Code != 200 {
		t.Fatal(result.Code, result.Body.String())
	}
}

func testHandler(t *testing.T) (*Handler, Event, *ecdsa.PrivateKey, *time.Time, *memoryStore) {
	t.Helper()
	v := fixture(t)
	private, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	if err != nil {
		t.Fatal(err)
	}
	now := time.Unix(v.Window*15+2, 0).UTC()
	root, _ := decode(v.CurrentSecret, 32)
	store := &memoryStore{events: map[string]Record{}}
	return &Handler{
			Audience: "test",
			Clock:    func() time.Time { return now },
			Authenticate: func(_ context.Context, token string) (Agent, error) {
				switch token {
				case "employee", "renewed":
					return Agent{ID: "agent-1", Enabled: true}, nil
				case "another":
					return Agent{ID: "agent-2", Enabled: true}, nil
				default:
					return Agent{}, ErrUnavailableIdentity
				}
			},
			Installation: func(_ context.Context, id string) (Installation, error) {
				return Installation{AgentID: "agent-1", Enabled: id == "device-key", PublicKey: &private.PublicKey}, nil
			},
			KioskKey: func(_ context.Context, kiosk string, step int64) (KioskKey, error) {
				if kiosk != v.KioskID || step != v.Window {
					return KioskKey{}, ErrUnavailableIdentity
				}
				return KioskKey{ID: v.KeyID, Secret: root, SiteID: "sede-1"}, nil
			},
			RateLimit: func(context.Context, string, string, bool) (time.Duration, error) { return 0, nil },
			Store:     store,
		}, Event{Audience: "test", EventID: eventID, Action: "entrada", CapturedAt: now,
			Evidence: Evidence{QR: v.QR, BLECode: v.BLE[1], QRMillis: 1, BLEMillis: 2}}, private, &now, store
}

func signedRequest(t *testing.T, event Event, private *ecdsa.PrivateKey) []byte {
	t.Helper()
	return signedRequestForKey(t, event, private, "device-key")
}

func signedRequestForKey(t *testing.T, event Event, private *ecdsa.PrivateKey, kid string) []byte {
	t.Helper()
	encode := base64.RawURLEncoding.EncodeToString
	header, err := json.Marshal(map[string]string{"alg": "ES256", "typ": "asistencia.fichada.v1", "kid": kid})
	if err != nil {
		t.Fatal(err)
	}
	payload, err := json.Marshal(event)
	if err != nil {
		t.Fatal(err)
	}
	input := encode(header) + "." + encode(payload)
	digest := sha256.Sum256([]byte(input))
	r, s, err := ecdsa.Sign(rand.Reader, private, digest[:])
	if err != nil {
		t.Fatal(err)
	}
	signature := make([]byte, 64)
	r.FillBytes(signature[:32])
	s.FillBytes(signature[32:])
	body, _ := json.Marshal(map[string]string{"jws": input + "." + encode(signature)})
	return body
}

func request(h http.Handler, token string, body []byte) *httptest.ResponseRecorder {
	req := httptest.NewRequest("POST", "/v1/fichadas", bytes.NewReader(body))
	req.Header.Set("Authorization", "Bearer "+token)
	req.Header.Set("Content-Type", "application/json")
	result := httptest.NewRecorder()
	h.ServeHTTP(result, req)
	return result
}

type memoryStore struct {
	sync.Mutex
	events map[string]Record
}

func (m *memoryStore) Get(_ context.Context, agent, id string) (Record, error) {
	m.Lock()
	defer m.Unlock()
	if record, ok := m.events[agent+id]; ok {
		return record, nil
	}
	return Record{}, ErrNotFound
}

func (m *memoryStore) Save(_ context.Context, record Record) (Record, error) {
	m.Lock()
	defer m.Unlock()
	key := record.AgentID + record.Receipt.EventID
	if current, ok := m.events[key]; ok {
		return current, nil
	}
	for _, current := range m.events {
		if record.ClaimsWindow() && current.ClaimsWindow() && current.AgentID == record.AgentID &&
			current.KioskID == record.KioskID && current.QRStep == record.QRStep {
			return Record{}, ErrWindowClaimed
		}
	}
	m.events[key] = record
	return record, nil
}
