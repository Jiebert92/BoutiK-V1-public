# BoutiK 0.8.3 | Historique d’un dossier

Base cumulative : 0.8.2. Code Android 93. Sources pour recette.

## Livré
- Dans Réglages → Journal des modifications → ⓘ, l’action « Filtrer sur ce dossier » sélectionne les entrées portant le même identifiant enregistré, sans inclure les identifiants voisins. Elle n’agrège pas les autres objets liés au dossier.
- Le raccourci conserve les autres filtres déjà appliqués et revient à la première page. Le dossier ciblé s’affiche au-dessus de la liste. « Retirer le filtre dossier » ne retire que ce critère; la réinitialisation générale les retire tous.
- La sélection ne devient active qu’après une lecture réussie. En cas d’échec, les résultats précédents restent disponibles. Les droits du propriétaire, l’établissement actif, la navigation et le schéma SQLite restent inchangés.

## Validation
10 contrôles ciblés ont réussi : 8 tests SQLite et 2 vérifications statiques de l’interface. Les cas couvrent notamment les dossiers aux identifiants voisins, la combinaison des filtres, l’établissement et la pagination. Le ZIP et l’archive intégrée au HTML sont identiques. Téléchargement de Gradle bloqué (`UnknownHostException: services.gradle.org`) avant compilation. Aucun APK livré ni essai sur appareil. Cette livraison ne clôt pas la refonte globale.

## Premier essai Android
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Dans une boutique de test, appliquer une période, ouvrir une entrée et choisir « Filtrer sur ce dossier ». Vérifier que seules les entrées du même identifiant restent visibles. Retirer le filtre dossier et vérifier que la période reste appliquée. Refaire avec deux dossiers portant des identifiants voisins.
