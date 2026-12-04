ALTER TABLE supplier_directory ADD COLUMN email TEXT;
ALTER TABLE customer_profiles ADD COLUMN email TEXT NOT NULL DEFAULT '';
