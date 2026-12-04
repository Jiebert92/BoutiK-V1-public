# Recette B34

Ouvrir `android-client` dans Android Studio, configurer JDK 17 et SDK Android 36. La première synchronisation nécessite l’accès à Gradle et aux dépôts déclarés.

```sh
cd android-client
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

Sous Windows : `gradlew.bat`. Exécuter d’abord sur une base d’essai, puis mettre à niveau une copie B12. Une compilation qui réussit produit un APK sous `android-client/app/build/outputs/apk/debug/`.

| Scénario | Contrôle d’acceptation |
|---|---|
| Charge de boutique, charge commune et frais de groupe | Même dialogue pour type et montant. Les charges de boutique ne modifient pas le coût rendu. La ventilation des charges d’acquisition totalise exactement les charges retenues. |
| Commande multi-variantes et réception partielle | Annuler le reliquat avec motif. Maintenir le stock reçu, les justificatifs et les avances; journaliser les lignes et refuser une confirmation sur une révision obsolète. |
| Facture fournisseur de 100 000 FCFA | Cas 0, 40 000, 100 000, 120 000. Le dernier donne 100 000 imputés et 20 000 d’avance, sans toucher à la caisse de vente. |
| Financement et isolation | Saisir le capital dans Fournisseurs > Trésorerie du magasin. Transférer un fonds à l’ouverture de caisse, puis régler un fournisseur sans session de vente ouverte. Rejouer la commande et vérifier qu’elle ne débite pas une seconde fois. Vérifier magasin B et moyen Mobile Money séparément. |
| Montant supérieur aux fonds du moyen | Vérifier qu’aucun achat ni paiement n’est écrit; corriger le moyen, le financement, ou conserver un paiement zéro. |
| Paiement externe et change | Conserver devise, taux et origine dans la trace; aucun débit de la trésorerie du magasin pour un paiement externe. |
| Montée de version 23 → 24 | L’historique, les achats, les acomptes et le stock existants restent tels quels. Le nouveau registre démarre sans capital inventé. |
