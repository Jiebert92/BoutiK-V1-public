# BoutiK 0.8.0 | Consultation du journal

Base cumulative : 0.7.9. Version Android : 0.8.0-JOURNAL-PERIODE, code 90. Livraison des sources pour recette.

## Livré
- Filtre par type d’action et période, bornes incluses. Une seule borne limite le journal avant ou après cette date; deux dates égales ciblent une journée. Les dates conservent la convention du journal, fondée sur la date de l’horodatage enregistré.
- Navigation Plus récent / Plus ancien et retour au début. La lecture prend une entrée de plus pour savoir s’il reste une page, mais affiche au plus 50 entrées.
- Le journal signale les critères qui ne sont pas encore appliqués. La liste, les critères appliqués et la page ne changent qu’après une lecture réussie. Réinitialisation en un geste.
- L’accès propriétaire et l’isolement par établissement sont conservés. Aucun changement de schéma, d’écriture du journal, de calcul ou de format d’export.

## Validation
Deux tests SQLite sur la requête intégrée : dates inclusives et bornes ouvertes, isolation du magasin et de l’événement, curseur et fin de liste. Vérification statique de la mise à jour des résultats après succès. Le téléchargement de Gradle est bloqué (`UnknownHostException: services.gradle.org`). Aucun APK livré ni essai sur appareil. La refonte globale n’est pas déclarée terminée.

## Recette Android
1. Ouvrir `Opaline_DEV/android-client` et compiler.
2. Dans Réglages > Journal des modifications, choisir Exports et une période. Vérifier les entrées aux deux dates limites et les détails d’un export.
3. Avec plus de 50 entrées, passer à Plus ancien puis revenir par Plus récent. Vérifier l’absence de doublons et l’absence de page vide au bout.
4. Modifier les dates sans appliquer, puis actualiser : vérifier que les résultats suivent les critères précédemment appliqués. Inverser les dates, puis réinitialiser.
