CREATE TABLE asistencia_events (
    agent_id text NOT NULL,
    event_id uuid NOT NULL,
    installation_key text NOT NULL,
    action text NOT NULL CHECK (action IN ('entrada', 'salida')),
    kiosk_id text,
    site_id text,
    qr_key text,
    ble_key text,
    qr_step bigint,
    ble_step bigint,
    captured_at timestamptz NOT NULL,
    received_at timestamptz NOT NULL,
    decision text NOT NULL CHECK (decision IN ('aceptada', 'aceptada_con_observacion', 'en_revision', 'rechazada')),
    signature_digest bytea NOT NULL CHECK (octet_length(signature_digest) = 32),
    receipt jsonb NOT NULL,
    PRIMARY KEY (agent_id, event_id),
    CHECK (decision = 'rechazada' OR (kiosk_id IS NOT NULL AND site_id IS NOT NULL AND qr_step IS NOT NULL))
);

CREATE UNIQUE INDEX asistencia_events_agent_kiosk_window
    ON asistencia_events (agent_id, kiosk_id, qr_step)
    WHERE decision <> 'rechazada';

CREATE TABLE asistencia_checkins (
    checkin_id uuid PRIMARY KEY,
    agent_id text NOT NULL,
    event_id uuid NOT NULL,
    UNIQUE (agent_id, event_id),
    FOREIGN KEY (agent_id, event_id) REFERENCES asistencia_events (agent_id, event_id)
);

CREATE TABLE asistencia_invalid_attempts (
    agent_id text NOT NULL,
    installation_key text NOT NULL,
    minute timestamptz NOT NULL,
    attempts integer NOT NULL,
    PRIMARY KEY (agent_id, installation_key, minute)
);

CREATE INDEX asistencia_invalid_attempts_minute ON asistencia_invalid_attempts (minute);
