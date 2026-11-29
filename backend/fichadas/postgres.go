package fichadas

import (
	"context"
	"database/sql"
	_ "embed"
	"encoding/json"
	"errors"
	"time"
)

//go:embed postgres.sql
var PostgresSchema string

type Postgres struct{ DB *sql.DB }

func (p Postgres) Get(ctx context.Context, agent, id string) (Record, error) {
	var record Record
	var digest, receipt []byte
	err := p.DB.QueryRowContext(ctx, `
		SELECT signature_digest, receipt
		FROM asistencia_events WHERE agent_id = $1 AND event_id = $2`, agent, id).Scan(&digest, &receipt)
	if errors.Is(err, sql.ErrNoRows) {
		return Record{}, ErrNotFound
	}
	if err != nil {
		return Record{}, err
	}
	if len(digest) != len(record.Digest) {
		return Record{}, errors.New("invalid stored event digest")
	}
	copy(record.Digest[:], digest)
	return record, json.Unmarshal(receipt, &record.Receipt)
}

func (p Postgres) Save(ctx context.Context, record Record) (Record, error) {
	tx, err := p.DB.BeginTx(ctx, &sql.TxOptions{Isolation: sql.LevelReadCommitted})
	if err != nil {
		return Record{}, err
	}
	defer tx.Rollback()
	receipt, err := json.Marshal(record.Receipt)
	if err != nil {
		return Record{}, err
	}
	result, err := tx.ExecContext(ctx, `
		INSERT INTO asistencia_events
			(agent_id,event_id,installation_key,action,kiosk_id,site_id,qr_key,ble_key,qr_step,ble_step,
			captured_at,received_at,decision,signature_digest,receipt)
		VALUES ($1,$2,$3,$4,NULLIF($5,''),NULLIF($6,''),NULLIF($7,''),NULLIF($8,''),NULLIF($9::bigint,0),NULLIF($10::bigint,0),
			$11,$12,$13,$14,CAST($15 AS jsonb)) ON CONFLICT DO NOTHING`,
		record.AgentID, record.Receipt.EventID, record.InstallationKey, record.Action,
		record.KioskID, record.SiteID, record.QRKey, record.BLEKey, record.QRStep, record.BLEStep,
		record.CapturedAt, record.Receipt.ReceivedAt, record.Receipt.Decision, record.Digest[:], string(receipt))
	if err != nil {
		return Record{}, err
	}
	inserted, err := result.RowsAffected()
	if err != nil {
		return Record{}, err
	}
	if inserted == 0 {
		if err := tx.Rollback(); err != nil {
			return Record{}, err
		}
		current, err := p.Get(ctx, record.AgentID, record.Receipt.EventID)
		if errors.Is(err, ErrNotFound) {
			return Record{}, ErrWindowClaimed
		}
		return current, err
	}
	if id := record.Receipt.CheckinID; id != "" {
		if _, err := tx.ExecContext(ctx, `
			INSERT INTO asistencia_checkins (checkin_id,agent_id,event_id) VALUES ($1,$2,$3)`,
			id, record.AgentID, record.Receipt.EventID); err != nil {
			return Record{}, err
		}
	}
	return record, tx.Commit()
}

// LimitInvalid uses PostgreSQL's clock and makes limits shared across API instances.
// Keep this table short-lived by running PruneInvalidAttempts periodically.
func (p Postgres) LimitInvalid(ctx context.Context, agent, key string, charge bool) (time.Duration, error) {
	var attempts int
	var milliseconds int64
	if charge {
		err := p.DB.QueryRowContext(ctx, `
			WITH clock AS (SELECT statement_timestamp() AS now),
			counters AS (
				INSERT INTO asistencia_invalid_attempts (agent_id,installation_key,minute,attempts)
				SELECT $1, keys.key, date_trunc('minute',clock.now), 1
				FROM clock CROSS JOIN (SELECT DISTINCT unnest(ARRAY['',$2]::text[]) AS key) AS keys
				ORDER BY keys.key
				ON CONFLICT (agent_id,installation_key,minute)
				DO UPDATE SET attempts = asistencia_invalid_attempts.attempts + 1
				RETURNING attempts
			)
			SELECT MAX(attempts), ceil(extract(epoch from (date_trunc('minute',now) + interval '1 minute' - now))*1000)
			FROM counters CROSS JOIN clock GROUP BY now`, agent, key).Scan(&attempts, &milliseconds)
		if err != nil {
			return 0, err
		}
	} else {
		err := p.DB.QueryRowContext(ctx, `
			WITH clock AS (SELECT statement_timestamp() AS now)
			SELECT COALESCE(MAX(a.attempts),0),
				ceil(extract(epoch from (date_trunc('minute',now) + interval '1 minute' - now))*1000)
			FROM clock LEFT JOIN asistencia_invalid_attempts a
			ON a.agent_id = $1 AND a.installation_key IN ('',$2) AND a.minute = date_trunc('minute',now)
			GROUP BY now`, agent, key).Scan(&attempts, &milliseconds)
		if err != nil {
			return 0, err
		}
	}
	if attempts >= 10 {
		return time.Duration(milliseconds) * time.Millisecond, nil
	}
	return 0, nil
}

func (p Postgres) PruneInvalidAttempts(ctx context.Context) error {
	_, err := p.DB.ExecContext(ctx, `DELETE FROM asistencia_invalid_attempts WHERE minute < now() - interval '1 day'`)
	return err
}
