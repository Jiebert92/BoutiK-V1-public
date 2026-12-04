# BoutiK 0.8.2 | Journal par auteur

Sources cumulatives de la 0.8.1, code Android 92. Livraison pour recette.

## Livré
- Réglages → Journal des modifications : filtre par identifiant exact du compte auteur, combinable avec le type d’action, les dates et la recherche par dossier ou motif. Ce filtre n’est pas une recherche par nom d’affichage.
- Détail d’une entrée : auteur affiché et bouton « Filtrer sur cet auteur ». Le raccourci conserve les autres critères déjà appliqués, revient à la première page et ne touche pas aux critères encore en cours de saisie. Les résultats, le filtre appliqué et la page ne changent qu’après une lecture réussie. Réinitialiser efface aussi l’auteur.
- Le filtrage se fait avant pagination dans l’établissement actif. Le contrôle propriétaire, le schéma, les événements écrits et la navigation principale restent inchangés.

## Validation
7 contrôles ciblés réussis : 6 sur SQLite et 1 vérification statique du raccourci et de la réinitialisation. Parmi les cas testés : identifiants similaires, isolation par établissement, combinaison période/motif/auteur et pagination. Le ZIP a été vérifié et le HTML contient le même ZIP. Le téléchargement de Gradle a bloqué la compilation (`UnknownHostException: services.gradle.org`). Aucun APK livré ni essai sur appareil. La refonte globale n’est pas clôturée.

## Recette prioritaire
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Avec un compte propriétaire dans une boutique de test, appliquer une période, ouvrir une entrée d’un autre compte et toucher « Filtrer sur cet auteur ». Vérifier que seules ses entrées de la période restent visibles, y compris sur les pages suivantes. Modifier un critère sans l’appliquer, vérifier que les résultats ne changent pas, puis réinitialiser. Refaire dans une autre boutique et avec un compte non propriétaire.
