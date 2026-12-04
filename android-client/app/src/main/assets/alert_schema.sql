CREATE TABLE IF NOT EXISTS alert_states(store TEXT NOT NULL, alert_key TEXT NOT NULL, kind TEXT NOT NULL, status TEXT NOT NULL CHECK(status IN ('ACTIVE','IN_PROGRESS','DONE')), signature TEXT NOT NULL, first_seen TEXT NOT NULL, updated_at TEXT NOT NULL, updated_by TEXT NOT NULL, PRIMARY KEY(store,alert_key));
CREATE INDEX IF NOT EXISTS idx_alert_states_store ON alert_states(store,status);
