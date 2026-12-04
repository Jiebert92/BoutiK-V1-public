# BoutiK 0.7.9 | Journal des exports

Livraison des sources Android cumulatives à partir de la 0.7.8. Les calculs des charges et le contenu des fichiers exportés restent inchangés.

## Livré
- Filtre Exports dans le journal du propriétaire. Les filtres de dates et la pagination du journal continuent de s’appliquer dans l’établissement actif.
- Les entrées distinguent Rapport d’activité et Catalogue. Les détails indiquent la période du rapport ou, pour le catalogue, le nombre de lignes si disponible. Le format figure sur la carte.
- La trace ne prouve pas la remise à un destinataire. Le partage texte n’est pas ajouté au journal.

## Vérifications et limites
Requête SQL du journal exécutée dans SQLite : tri, isolation par établissement, date, exclusion des autres événements et pagination vérifiés. Raccordement du filtre et lecture des métadonnées vérifiés dans le code. Compilation Android et recette appareil non validées. Aucun APK fourni.

## Recette prioritaire
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Comme propriétaire, exporter un rapport d’activité en PDF et CSV, puis vérifier le type, le format, la période et l’auteur dans le journal. Refaire avec Tout l’historique, un export Catalogue et un autre établissement. Vérifier également l’accès propriétaire.
