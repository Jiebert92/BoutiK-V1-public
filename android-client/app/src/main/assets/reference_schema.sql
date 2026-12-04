-- VF-8 additive schema; activated at commerce version 14.
-- Références lisibles du Master §6 (commande CMD, lot LOT, réception REC,
-- transfert TRF, retour fournisseur RTF) : un compteur de séquence par
-- boutique, type et année, et la table d'attribution référence ↔ objet.
-- L'attribution se fait à la création de l'objet, dans la même transaction
-- que la commande métier (donc jamais de doublon, jamais de trou rejoué).
-- Les objets créés avant cette version ne sont pas réécrits : ils restent
-- sans référence plutôt que de recevoir un numéro fabriqué après coup.
CREATE TABLE IF NOT EXISTS reference_counters(store TEXT NOT NULL,kind TEXT NOT NULL,year INTEGER NOT NULL,last_seq INTEGER NOT NULL CHECK(last_seq>=0),PRIMARY KEY(store,kind,year));
CREATE TABLE IF NOT EXISTS object_references(store TEXT NOT NULL,kind TEXT NOT NULL,object_id TEXT NOT NULL,reference TEXT NOT NULL,PRIMARY KEY(store,kind,object_id),UNIQUE(store,reference));
