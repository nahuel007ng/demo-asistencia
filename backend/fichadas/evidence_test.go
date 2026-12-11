package fichadas

import (
	"encoding/json"
	"os"
	"testing"
)

type evidenceVector struct {
	Window                                                           int64
	KioskID, KeyID, QR, PreviousSecret, CurrentSecret, OtherKioskBle string
	BLE                                                              []string
}

func fixture(t *testing.T) evidenceVector {
	t.Helper()
	data, err := os.ReadFile("../../protocol/fixtures/production-v3.json")
	if err != nil {
		t.Fatal(err)
	}
	var vector evidenceVector
	if err := json.Unmarshal(data, &vector); err != nil {
		t.Fatal(err)
	}
	return vector
}

func TestEvidenceWithRotatedKeys(t *testing.T) {
	v := fixture(t)
	previous, _ := decode(v.PreviousSecret, 32)
	current, _ := decode(v.CurrentSecret, 32)
	lookup := func(kiosk string, step int64) (KioskKey, error) {
		if kiosk != v.KioskID {
			t.Fatalf("unexpected kiosk %s", kiosk)
		}
		if step < v.Window {
			return KioskKey{ID: "k02", Secret: previous}, nil
		}
		return KioskKey{ID: v.KeyID, Secret: current}, nil
	}
	step, err := validateEvidence(Evidence{QR: v.QR, BLECode: v.BLE[0], QRMillis: 3, BLEMillis: 1}, lookup)
	if err != nil || step.BLE != v.Window-1 || step.QR != v.Window {
		t.Fatalf("step = %+v, error = %v", step, err)
	}
	for _, bad := range []Evidence{
		{QR: v.QR, BLECode: v.BLE[0], QRMillis: 1, BLEMillis: 3},
		{QR: v.QR, BLECode: v.OtherKioskBle, QRMillis: 1, BLEMillis: 3},
		{QR: v.QR + "A", BLECode: v.BLE[1]},
		{QR: "v2|lab-kiosco-01|689177|113333333", BLECode: v.BLE[1]},
	} {
		if _, err := validateEvidence(bad, lookup); err == nil {
			t.Fatalf("accepted %+v", bad)
		}
	}
}
