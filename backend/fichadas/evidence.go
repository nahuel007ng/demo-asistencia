package fichadas

import (
	"crypto/hmac"
	"crypto/sha256"
	"encoding/base64"
	"encoding/binary"
	"errors"
	"regexp"
	"strconv"
	"strings"
)

const ProductionServiceUUID = "A60C6017-68BD-491A-AD3D-0B0294B6A2CC"

// ErrUnavailableIdentity can be returned by registries for unknown, inactive or revoked entities.
var ErrUnavailableIdentity = errors.New("identity unavailable")
var errEvidence = errors.New("invalid evidence")
var identifier = regexp.MustCompile(`^[a-z0-9][a-z0-9_-]{0,31}$`)

type KioskKey struct {
	ID     string
	Secret []byte
	SiteID string
}

type Evidence struct {
	QR        string `json:"qr"`
	BLECode   string `json:"ble_code"`
	QRMillis  int    `json:"qr_elapsed_ms"`
	BLEMillis int    `json:"ble_elapsed_ms"`
}

type evidenceWindows struct {
	QR, BLE         int64
	Kiosk, SiteID   string
	KeyID, BLEKeyID string
}

func validateEvidence(e Evidence, lookup func(string, int64) (KioskKey, error)) (evidenceWindows, error) {
	if len(e.QR) > 172 || e.QRMillis < 0 || e.QRMillis > 15000 || e.BLEMillis < 0 || e.BLEMillis > 15000 {
		return evidenceWindows{}, errEvidence
	}
	fields := strings.Split(e.QR, "|")
	if len(fields) != 8 || fields[0] != "v3" || !identifier.MatchString(fields[1]) || !identifier.MatchString(fields[2]) {
		return evidenceWindows{}, errEvidence
	}
	step, err := strconv.ParseInt(fields[3], 10, 64)
	if err != nil || step < 1 || step > 16893486718 || strconv.FormatInt(step, 10) != fields[3] {
		return evidenceWindows{}, errEvidence
	}
	tag, tagOK := decode(fields[7], 16)
	ble, bleOK := decode(e.BLECode, 10)
	if !tagOK || !bleOK {
		return evidenceWindows{}, errEvidence
	}
	var marks [3][]byte
	for i := range marks {
		mark, ok := decode(fields[4+i], 16)
		if !ok {
			return evidenceWindows{}, errEvidence
		}
		marks[i] = mark
	}
	key, err := lookup(fields[1], step)
	if err != nil {
		return evidenceWindows{}, err
	}
	if len(key.Secret) != 32 || key.ID != fields[2] ||
		!hmac.Equal(tag, mac(mac(key.Secret, []byte("asis-qr-v3")), []byte(strings.Join(fields[:7], "|")))[:16]) {
		return evidenceWindows{}, errEvidence
	}
	for i, mark := range marks {
		offset := int64(i - 1)
		if offset < 0 && e.BLEMillis > e.QRMillis || offset > 0 && e.BLEMillis < e.QRMillis {
			continue
		}
		bleStep := step + offset
		counter := binary.BigEndian.AppendUint64(nil, uint64(bleStep))
		sum := sha256.Sum256(append(append([]byte("asis-ble-commit-v3"), counter...), ble...))
		if !hmac.Equal(mark, sum[:16]) {
			continue
		}
		bleKey := key
		if offset != 0 {
			bleKey, err = lookup(fields[1], bleStep)
			if err != nil {
				return evidenceWindows{}, err
			}
		}
		if len(bleKey.Secret) == 32 && hmac.Equal(ble, mac(mac(bleKey.Secret, []byte("asis-ble-v3")), counter)[:10]) {
			return evidenceWindows{QR: step, BLE: bleStep, Kiosk: fields[1], SiteID: bleKey.SiteID, KeyID: key.ID, BLEKeyID: bleKey.ID}, nil
		}
	}
	return evidenceWindows{}, errEvidence
}

func decode(text string, size int) ([]byte, bool) {
	if len(text) != base64.RawURLEncoding.EncodedLen(size) {
		return nil, false
	}
	value, err := base64.RawURLEncoding.Strict().DecodeString(text)
	return value, err == nil && len(value) == size && base64.RawURLEncoding.EncodeToString(value) == text
}

func mac(key, input []byte) []byte {
	hash := hmac.New(sha256.New, key)
	hash.Write(input)
	return hash.Sum(nil)
}
