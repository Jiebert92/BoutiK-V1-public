# BoutiK 0.6.6 | Catalogue et journal des modifications

Projet cumulatif issu de la 0.6.5, versionCode 76. Sources pour recette. Schéma SQLite, volet latéral, barre supérieure et calculs de vente de la 0.6.5 inchangés.

## Appliqué
- **Catalogue → fiche de la variante → Conditionnements** : tuiles dans la fiche et cartes partagées avec **Approvisionnement → Articles → Je vends en**. La carte montre le format, son état de vente et son tarif ou le prix selon l’unité de stock. ⓘ ouvre l’équivalence sans modifier la fiche. Le basculement vente est réservé aux formats actifs non archivés à conversion déterministe, avec le droit d’écriture du catalogue.
- **Tarif** : menu ⋮ sur un format activé, même commande de dépôt et même tarif dans les deux parcours. Un champ vide rétablit le prix selon l’unité de stock. La conversion et l’ajout de formats depuis la fiche catalogue restent réservés au mode Expert et aux droits existants.
- **Archivage / réactivation** : action ciblée dans ⋮ de la fiche Catalogue, avec motif et audit existants. L’archivage bloque l’utilisation active du format sans effacer les ventes et factures antérieures. Le filtre Catalogue existant permet de retrouver les archives.
- **Journal du propriétaire** : filtres par date enregistrée (préfixe ISO de l’horodatage) et par type d’action (toutes, archives et retraits, tarifs). Les filtres sont appliqués en base avant la pagination et restent actifs sur les pages suivantes. Aucun accès à un autre établissement. Les nouvelles modifications de tarif portent le libellé et les montants avant/après; le journal distingue archivage et réactivation.

## Vérification
- 49 contrôles locaux réussis. Le nouveau test SQLite exécute la requête du dépôt sur le schéma livré avec 60 actions correspondantes et des actions hors date, hors établissement et hors catégorie. Le second contrôle vérifie les branchements et les gardes des deux écrans. Ce ne sont pas des tests Android.
- `:app:assembleDebug` s’arrête avant compilation : `UnknownHostException: services.gradle.org` lors du téléchargement de Gradle 9.1.0. Aucun APK produit.
- ZIP vérifié et identique au ZIP encapsulé en HTML. Ouvrir `Opaline_DEV/android-client` avec JDK 17 et SDK 36.

## Recette prioritaire
1. Dans le Catalogue, ouvrir la fiche d’une variante, activer un format et lui donner un prix. Ouvrir le même format dans Approvisionnement : le prix et l’état doivent correspondre. Effacer le prix et vérifier le retour au calcul par unité de stock.
2. Archiver le format avec motif, vérifier son absence en caisse et la conservation d’une ancienne facture, puis réactiver depuis le Catalogue. Vérifier les traces dans le journal et l’isolation avec un autre établissement et un compte sans droits d’écriture.
3. Vérifier la lisibilité des cartes et du menu ⋮ sur téléphone et tablette, puis reprendre les scénarios caisse, réservation et salle du rapport 0.6.5.

## Ce qui n’est pas terminé
La recette et la compilation Android restent ouvertes. Cette version ne généralise pas les retraits journalisés à toutes les entités ni les composants aux formulaires spécialisés non traités. Les offres composites et le prélèvement automatique multi-lots en salle demeurent hors périmètre de cette livraison. Les rapports antérieurs restent dans le ZIP.
