CREATE TABLE IF NOT EXISTS funding_withdrawal_motifs(store TEXT NOT NULL, id TEXT NOT NULL, label TEXT NOT NULL CHECK(length(trim(label)) BETWEEN 1 AND 120), icon TEXT NOT NULL, active INTEGER NOT NULL CHECK(active IN (0,1)), actor TEXT NOT NULL, at TEXT NOT NULL, PRIMARY KEY(store, id));
ALTER TABLE store_funding ADD COLUMN motif TEXT;
ALTER TABLE store_funding ADD COLUMN occurred_on TEXT;
