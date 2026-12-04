# BoutiK — Corrections post-audit — Blocs A et B

## Bloc A — Moteur universel de suppression
- Ajout de `DeletionPolicy` avec cycle de vie DRAFT / SAVED_UNUSED / HISTORICAL / ACTIVE_CRITICAL.
- Modes : DISCARD / ARCHIVE / CANCEL / WITHDRAW / BLOCKED.
- Criticité : LOW / MEDIUM / HIGH / CRITICAL.
- Prise en compte de dépendances : mouvements, documents, enfants, liens actifs, montant.
- Dialogue partagé `DeletionConfirmDialog` : confirmation proportionnée au risque, motif obligatoire pour l'historique critique, blocage d'une entité active.
- Le repository calcule désormais la décision de suppression pour CATEGORY, FAMILY, ITEM, PACKAGING et SUPPLIER à partir des dépendances réelles disponibles.
- Aucun `DELETE` physique n'est introduit pour les entités Catalogue.
- Ajout d'une requête `DeletedItems` basée sur la table `audit`, donc sans journal concurrent.
- Ajout du panneau Paramètres `Éléments supprimés`, destiné à exposer archives/retraits/suppressions logiques avec auteur/date/motif.

## Bloc B — Catalogue et référentiels
- La politique d'archivage existante est conservée comme mécanisme de persistance pour catégories, produits, variantes, conditionnements et fournisseurs : elle préserve l'historique et écrit `CATALOG_ARCHIVE_CHANGED`.
- Le vocabulaire de l'éditeur est harmonisé : `Supprimer / archiver` et `Restaurer`, avec explication explicite de la conservation d'historique.
- Le moteur A permet maintenant à l'UI Catalogue de déterminer à terme si une action doit être Retirer, Archiver ou Bloquer au lieu d'afficher une poubelle aveugle.
- Les valeurs/référentiels supprimés restent traçables par les événements `REFERENCE_REMOVED/RESTORED` déjà existants.
- Tests unitaires ajoutés pour brouillon, historique et entité active critique.

## Limite de validation
Les contrôles statiques A/B passent. La compilation Android/JUnit dépend encore de la distribution Gradle 9.1.0, indisponible localement dans ce bac à sable sans réseau. Le journal de tentative est livré séparément.
