CREATE TABLE IF NOT EXISTS customer_stores(customer TEXT NOT NULL REFERENCES customers(id), store TEXT NOT NULL, PRIMARY KEY(customer,store));
CREATE TABLE IF NOT EXISTS draft_context(id TEXT PRIMARY KEY, store TEXT NOT NULL, actor TEXT NOT NULL, customer TEXT REFERENCES customers(id));
CREATE TABLE IF NOT EXISTS payment_receipts(id TEXT PRIMARY KEY, payment TEXT NOT NULL UNIQUE REFERENCES payments(id), snapshot TEXT NOT NULL);
INSERT OR IGNORE INTO customer_stores(customer,store) SELECT DISTINCT c.id,a.store FROM customers c JOIN audit a ON a.object_id=c.id AND a.event='CUSTOMER_CREATED';
CREATE INDEX IF NOT EXISTS idx_customer_stores_store ON customer_stores(store);
CREATE TRIGGER IF NOT EXISTS immutable_customer_stores_update BEFORE UPDATE ON customer_stores BEGIN SELECT RAISE(ABORT,'IMMUTABLE_VALIDATED_DATA'); END;
CREATE TRIGGER IF NOT EXISTS immutable_customer_stores_delete BEFORE DELETE ON customer_stores BEGIN SELECT RAISE(ABORT,'IMMUTABLE_VALIDATED_DATA'); END;
CREATE TRIGGER IF NOT EXISTS immutable_payment_receipts_update BEFORE UPDATE ON payment_receipts BEGIN SELECT RAISE(ABORT,'IMMUTABLE_VALIDATED_DATA'); END;
CREATE TRIGGER IF NOT EXISTS immutable_payment_receipts_delete BEFORE DELETE ON payment_receipts BEGIN SELECT RAISE(ABORT,'IMMUTABLE_VALIDATED_DATA'); END;
