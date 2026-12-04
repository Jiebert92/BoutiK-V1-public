# BoutiK 0.9.4-T56 : clôture de la refonte tablette, blocs 1 à 6

Cette archive reprend T56 et ajoute un correctif ciblé de l’encaissement. Le choix reste un seul projet Android avec état et opérations métier communs, plutôt que deux applications divergentes ou un simple agrandissement du téléphone.

## Bloc 5
- Tablette large : catalogue et panier côte à côte, bouton Encaisser et total fixes. L’ancien bouton intérieur est masqué dans cette seule disposition pour ne pas présenter deux actions identiques. Les gardes du montant et de la caisse restent les mêmes. En fenêtre compacte ou sur téléphone, les accès existants restent en place.
- Salle : panneau de table côte à côte sur grande fenêtre, disposition empilée si l’espace manque. Le prédicat smartphone est conservé.

## Bloc 6
- Clients et factures : liste et détail sur tablette large, navigation directe sur smartphone. Les actions de facture réutilisent la requête existante pour le solde courant. Paramètres adaptés à la fenêtre. Aucune migration ni modification des permissions.

## Résultats
- 23 contrôles ciblés exécutés et réussis après ajout du test instrumenté aux sources; contrôle de syntaxe Kotlin et seuils JVM inclus.
- Suite de régression locale : Bilan de la suite complète non disponible lors de la fermeture du paquet. Voir le journal.
- Test Compose `TabletT56CheckoutTest` ajouté, non exécuté. Gradle 9.1.0 n’a pas pu être téléchargé (`UnknownHostException: services.gradle.org`). Aucun APK produit ni rendu sur appareil validé.
- Journaux dans `delivery/tablette_t56_qualification/`. Les rapports des livraisons précédentes sont historiques.

## Compilation et recette
Extraire le ZIP puis ouvrir `android-client` dans Android Studio avec JDK 17 et SDK Android 36. La première synchronisation nécessite l’accès aux dépôts. Dans `android-client` :

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

Sous Windows, remplacer `./gradlew` par `gradlew.bat`. Tester en portrait et paysage sur un téléphone puis une tablette. Sur une base de recette, effectuer une vente avec caisse ouverte; tourner et réduire la fenêtre avec un panier en cours; vérifier le total, un seul bouton fixe en mode large et une seule vente enregistrée. Tester aussi le refus caisse fermée, le détail de table, la fiche client, l’ouverture d’une facture et le retour aux filtres, puis les paramètres avec grande police. Ne pas déployer sur données réelles avant cette validation.
