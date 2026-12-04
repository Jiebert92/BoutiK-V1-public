# BoutiK — Point de contrôle final de la refonte totale en 6 blocs

## Statut global
REFONTE 6 BLOCS : TRAITÉE DANS LES SOURCES.
Validation Android restant externe : compilation et recette sur machine disposant de Gradle 9.1.0/JDK 17/SDK Android 36.

## Référence visuelle
`Designer (6).png` reste la boussole : grandes cartes, hiérarchie claire, ⓘ, ⋮, + contextuel, faible densité, téléphone et tablette.

## Blocs
1. Fondations UX et composants universels — TRAITÉ.
2. Catalogue : Produit → caractéristiques → variantes — TRAITÉ.
3. Conditionnements, unités, conversions, achat/vente — TRAITÉ.
4. Approvisionnement complet — TRAITÉ.
5. Généralisation aux autres parcours et verticales — TRAITÉ.
6. Consolidation, connexions, audit et clôture — TRAITÉ.

## Décisions verrouillées
- `Choisir` est remplacé par la valeur sélectionnée ; loupe permanente ; + distinct et contextuel.
- Produit, variante, conditionnement et lot sont des niveaux distincts.
- Recherche Produit ne retourne pas les variantes comme produits.
- Variante = combinaison de valeurs de caractéristiques.
- Conditionnements achat/vente utilisent un moteur déterministe commun relié à une unité de référence.
- Plusieurs conditionnements/quantités sont permis par variante.
- Approvisionnement conserve lot, fournisseur, articles/variantes, charges, commandes, achat direct, réception et justificatifs.
- Les composants partagés et repositories existants sont les sources de vérité ; aucune nouvelle implémentation locale concurrente ne doit être introduite.
- Bar & Restaurant conserve le moteur spatial salle/zone/table/place existant ; la grammaire visuelle est généralisée sans dégrader ce modèle en simples listes.

## Porte de sortie
Ne rouvrir un bloc traité que sur anomalie démontrée par compilation, test, recette ou écart fonctionnel reproductible. La prochaine étape normale est la compilation et recette réelles, pas une nouvelle refonte conceptuelle.
