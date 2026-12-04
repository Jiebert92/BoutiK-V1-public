CREATE TABLE IF NOT EXISTS funding_corrections(store TEXT NOT NULL, original_op TEXT NOT NULL, correction_op TEXT NOT NULL, action TEXT NOT NULL CHECK(action IN ('CORRECT','VOID')), at TEXT NOT NULL, actor TEXT NOT NULL, reason TEXT NOT NULL, PRIMARY KEY(store, original_op, correction_op));
CREATE INDEX IF NOT EXISTS funding_corrections_original ON funding_corrections(store, original_op);
