DROP INDEX IF EXISTS funding_one_initial;
CREATE TABLE IF NOT EXISTS funding_history(store TEXT NOT NULL, id TEXT NOT NULL, at TEXT NOT NULL, day TEXT NOT NULL, actor TEXT NOT NULL, role TEXT NOT NULL, device TEXT NOT NULL, action TEXT NOT NULL CHECK(action IN ('CREATE','UPDATE','DELETE')), kind TEXT NOT NULL, method TEXT NOT NULL, original_op TEXT NOT NULL, old_amount INTEGER, new_amount INTEGER NOT NULL, reason TEXT NOT NULL, PRIMARY KEY(store, id));
CREATE INDEX IF NOT EXISTS funding_history_store_at ON funding_history(store, at DESC);
