# BoutiK 0.9.3-T56 | Point de contrôle cumulatif

Base : archive tablette T34. Les adaptations précédentes sont incluses. Aucun nouveau moteur de vente, aucune migration de données et aucun changement des règles d’accès.

## Bloc 5 : vente, encaissement et salle
- Catalogue et panier côte à côte sur tablette large, chacun défilable. Le bouton fixe Encaisser utilise la même action, le même total et les mêmes gardes que le parcours existant. Les positions de défilement restent portées par le composant de vente lors du changement de disposition.
- Salle : panneau de table côte à côte quand la fenêtre et la largeur du contenu le permettent. Disposition empilée sur une tablette trop étroite. Sur téléphone, le prédicat précédent est conservé.

## Bloc 6 : clients, factures et paramètres
- Client : liste et dossier côte à côte sur tablette large. Les opérations du dossier restent reliées au module commercial existant.
- Factures : aperçu non modifiant de la facture sélectionnée. L’accès aux actions charge la situation actuelle par la même requête que le raccourci direct sur smartphone. Les filtres et la pagination restent en place.
- Paramètres : trois présentations selon l’espace disponible, avec conservation du comportement smartphone.

## Arbitrage
Une interface seulement agrandie gaspille de l’espace. Des écrans et parcours entièrement séparés doubleraient les règles à maintenir. Solution retenue : composer les mêmes actions dans des panneaux distincts sur tablette large, et conserver les branches smartphone.

## Qualification
- TESTS.log : contrôles ciblés exécutés, dont syntaxe Kotlin et régressions des parcours existants. Trois assertions de la suite T34 ont été réalignées sur le code actuel; cela ne constitue pas un changement métier.
- BUILD.log : compilation Android bloquée avant la compilation Kotlin. Gradle 9.1.0 n’est pas local et services.gradle.org ne se résout pas dans l’environnement. Aucun APK produit. Pas de validation visuelle instrumentée ni de preuve de non-régression sur appareil.

## Acceptation Android
Ouvrir android-client dans Android Studio, synchroniser Gradle et lancer :
```
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```
Contrôler sur smartphone et tablette en portrait, paysage et fenêtre réduite : panier conservé, encaissement unique avec caisse ouverte, retour depuis la fiche de facture, attribution table/siège, conservation de la section Paramètres et lisibilité avec une police agrandie. Comparer les parcours smartphone à T34 avant validation finale.
