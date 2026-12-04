-- VF-3 additive schema; activated at commerce version 12.
-- Commandes multi-lignes et cycle de vie (Master §20.1) : l'en-tête de
-- commande regroupe des lignes d'approvisionnement existantes, sans toucher
-- ni aux supplies ni à purchase_supply_details (historique immuable).
CREATE TABLE IF NOT EXISTS purchase_orders(id TEXT PRIMARY KEY,store TEXT NOT NULL,supplier_id TEXT,invoice TEXT,status TEXT NOT NULL CHECK(status IN ('ORDERED','CONFIRMED','SHIPPED','IN_TRANSIT','CLOSED','CANCELLED')),disputed INTEGER NOT NULL DEFAULT 0 CHECK(disputed IN (0,1)),rest_cancelled INTEGER NOT NULL DEFAULT 0 CHECK(rest_cancelled IN (0,1)),ordered_at TEXT NOT NULL,expected_at TEXT,actor TEXT NOT NULL,revision INTEGER NOT NULL DEFAULT 0 CHECK(revision>=0),FOREIGN KEY(store,supplier_id) REFERENCES supplier_directory(store,id));
CREATE TABLE IF NOT EXISTS purchase_order_lines(order_id TEXT NOT NULL REFERENCES purchase_orders(id),supply TEXT PRIMARY KEY REFERENCES supplies(id));
-- Fiche internationale du fournisseur (Master §19) : compléments structurés
-- de supplier_directory, dans une table détail comme les autres fiches.
CREATE TABLE IF NOT EXISTS supplier_profiles(store TEXT NOT NULL,supplier TEXT NOT NULL,country TEXT,kind TEXT,currency TEXT,contact TEXT,city TEXT,lead_days INTEGER CHECK(lead_days BETWEEN 0 AND 3650),terms TEXT,PRIMARY KEY(store,supplier),FOREIGN KEY(store,supplier) REFERENCES supplier_directory(store,id));
-- Acompte fournisseur rattaché à une commande : le mouvement de compte
-- existant (supplier_account_entries) gagne un lien visible des deux côtés.
CREATE TABLE IF NOT EXISTS supplier_advance_orders(entry TEXT PRIMARY KEY REFERENCES supplier_account_entries(id),order_id TEXT NOT NULL REFERENCES purchase_orders(id));
CREATE INDEX IF NOT EXISTS purchase_orders_store ON purchase_orders(store,status);
CREATE INDEX IF NOT EXISTS purchase_order_lines_order ON purchase_order_lines(order_id);
