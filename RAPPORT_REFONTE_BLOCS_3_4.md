# BoutiK — Refonte totale — Blocs 3/6 et 4/6

## Bloc 3 — Conditionnements, conversions, achat et vente
- Le moteur de conditionnement est unique : un conditionnement déterministe est lié à l'unité de référence par un ratio numerator/denominator.
- Une variante peut porter plusieurs conditionnements d'achat, chacun avec sa quantité.
- Un nouveau conditionnement peut être créé dans la carte même de la variante avec nom + conversion, sans changer de moteur ni revenir en arrière.
- L'ancienne case abstraite « lien entre les conditionnements » est supprimée. Les relations sont maintenant déduites par leur unité de référence commune.
- Exemple supporté : Ballot = 288 pièces, Carton = 24 pièces, donc le moteur sait comparer Ballot, Carton et Pièce sans stocker une seconde conversion concurrente Ballot→Carton.
- `Je vends en` est indépendant de `J'achète en`. Les formats choisis pour la caisse sont persistés via le référentiel `@SALE_PACK`.
- Les formats de vente doivent être déterministes ; le moteur de caisse existant continue donc d'utiliser la même conversion que le stock.
- La création multi-variantes persiste désormais atomiquement les conditionnements nouvellement créés, leurs conversions, les formats de vente, puis les lignes d'achat.
- Correction d'une anomalie de table dans la création groupée : `catalog_item` → `catalog_items`.

## Bloc 4 — Approvisionnement complet
- Le parcours existant de lot/fournisseur est conservé et aligné sur la grammaire UX partagée.
- Les lignes d'approvisionnement permettent plusieurs articles/variantes et leurs présentations.
- L'action d'ajout d'article/variante est rendue pleine largeur et explicite.
- Fournisseur et type fournisseur réutilisent le moteur Choisir/recherche/+.
- Charges communes : Type de charge utilise `SearchCreateChoice`, avec création immédiate d'un type manquant via `reference_choices @LOT_CHARGE`.
- L'ajout de charge commune est présenté comme une action pleine largeur ; le calcul/répartition existant reste branché sur `saveLotCommonCharge`.
- Commande suivie, achat direct, justificatif, date, réception et réception partielle restent sur les repositories existants afin de préserver les invariants de stock et de journalisation.
- Les formats de vente sont raccordés au même catalogue de conditionnements, pas à un référentiel concurrent.

## Contrôles
- Audit blocs 1–2 rejoué : OK.
- Audit blocs 3–4 : OK.
- Recherche des anciennes bascules `conversionLink` : aucune dans le nouvel éditeur.
- Recherche de l'anomalie `INSERT INTO catalog_item(` : aucune occurrence restante.
- La compilation Android complète reste bloquée avant compilation par l'absence locale de Gradle 9.1.0 et l'indisponibilité réseau de services.gradle.org. Cette limite est documentée, elle n'est pas présentée comme une compilation réussie.

## Frontière
Les blocs 3 et 4 sont maintenant verrouillés. Les blocs 5 et 6 devront généraliser les composants et conventions à l'ensemble des parcours/verticales, puis effectuer l'audit final de cohérence et de connexions.
