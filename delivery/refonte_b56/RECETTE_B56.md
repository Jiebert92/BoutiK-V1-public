# Recette Android B56

Ouvrir `android-client` dans Android Studio avec JDK 17 et SDK Android 36. La première synchronisation nécessite l’accès aux dépôts Gradle. Sous Windows, remplacer `./gradlew` par `gradlew.bat`.

```sh
cd android-client
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

Scénarios d’acceptation sur une base d’essai, puis sur une copie d’une base B34 :

1. Vendre sans sélectionner de client. Vérifier la facture originale et son apparition dans l’historique. Archiver un client ayant déjà acheté : aucune nouvelle vente, réservation ou demande de crédit pour ce client, mais l’ancienne créance et sa facture restent accessibles. Restaurer le client et réessayer.
2. En restaurant, ouvrir une séance et vérifier que le filtre des tables libres l’exclut. Fermer la séance, vérifier qu’elle réapparaît sans perdre les contrôles de plan. Essayer aussi sur téléphone, tablette et avec une grande police.
3. Dans deux magasins, exporter des factures portant le même numéro. Ouvrir les deux fichiers depuis le partage et vérifier les données propres à chaque magasin.
4. Vendre deux articles à 500 FCFA avec un coût de 200 FCFA chacun. Modifier le coût rendu après la vente : la marge de 600 FCFA ne doit pas changer. Rendre un article vendable : CA net 500 FCFA et marge 300 FCFA. Sur un cas distinct, mettre le retour en quarantaine : CA net 500 FCFA et marge 100 FCFA.
5. Enregistrer 50 FCFA de charge réelle autorisée et échue aujourd’hui : le résultat suivi baisse de 50 FCFA. Un apport n’augmente ni le CA ni le résultat. Essayer avec un rôle sans accès au compte fournisseur : ne pas afficher la trésorerie.
6. Mettre à niveau une copie B34 : les factures, dossiers et soldes demeurent intacts. Pour les lignes d’avant B56 sans coût figé, vérifier que la marge est signalée comme non calculable et qu’aucun montant n’est substitué.

Les scénarios Android ci-dessus sont à exécuter. Ne pas traiter les tests SQLite locaux comme une recette Android.
