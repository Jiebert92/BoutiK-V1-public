CREATE TABLE IF NOT EXISTS floor_zones(store TEXT NOT NULL,name TEXT NOT NULL CHECK(length(trim(name)) BETWEEN 1 AND 100),actor TEXT NOT NULL,at TEXT NOT NULL,PRIMARY KEY(store,name));
CREATE UNIQUE INDEX IF NOT EXISTS floor_zones_name ON floor_zones(store,lower(trim(name)));
INSERT OR IGNORE INTO floor_zones(store,name,actor,at) SELECT store,trim(json_extract(data,'$.zone')),'migration','2026-11-23T00:00:00Z' FROM sector_documents WHERE kind='TABLE' AND json_valid(data) AND length(trim(json_extract(data,'$.zone'))) BETWEEN 1 AND 100;
