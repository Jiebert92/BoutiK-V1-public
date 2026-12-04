-- VF-5 additive schema; activated at commerce version 13.
-- Attaches photo génériques (mécanisme unique) : l'image vit dans un fichier
-- de l'application (dossier photos), la base ne garde que la référence —
-- entité, identifiant, chemin relatif, empreinte, date et auteur. Les
-- anciennes photos sectorielles (sector_photos, base64 en base) restent
-- lisibles ; toute nouvelle photo passe par cette table.
CREATE TABLE IF NOT EXISTS attachments(id TEXT PRIMARY KEY,store TEXT NOT NULL,entity TEXT NOT NULL CHECK(entity IN ('PRODUCT','SUPPLY','ORDER','SUPPLIER','CHARGE','RISK')),entity_id TEXT NOT NULL,sub_id TEXT,path TEXT NOT NULL,caption TEXT NOT NULL DEFAULT '',sha256 TEXT NOT NULL,at TEXT NOT NULL,actor TEXT NOT NULL,op TEXT NOT NULL REFERENCES operations(id) DEFERRABLE INITIALLY DEFERRED);
CREATE INDEX IF NOT EXISTS attachments_lookup ON attachments(store,entity,entity_id);
