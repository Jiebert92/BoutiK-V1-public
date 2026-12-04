# Recette B12

## Compiler le projet

Extraire le ZIP. Dans Android Studio, ouvrir le dossier `android-client`, utiliser JDK 17 et installer Android SDK Platform 36, Build-Tools 36.0.0 et Platform-Tools. La première synchronisation nécessite l’accès à Gradle 9.1.0 et aux dépôts déclarés dans le projet.

```sh
cd android-client
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

Sous Windows, utiliser `gradlew.bat` à la place de `./gradlew`. L’APK de débogage est produit dans `android-client/app/build/outputs/apk/debug/` uniquement si la première commande réussit. Le workflow Android fourni est aussi utilisable dans un dépôt configuré. Cette livraison n’est pas un APK.

## Parcours à exécuter sur base d’essai

| Cas | Résultat attendu |
|---|---|
| Produit simple depuis Catalogue puis Approvisionnement | Même écran, unité exacte, aucune étape variante obligatoire. Retour d'étape sans perte de la saisie. |
| Produit à deux variantes avec valeurs personnalisées | Seulement les deux références choisies; pas de référence générique supplémentaire. La combinaison répétée est refusée; la création en achat donne une ligne par variante. |
| Variante existante insérée en deuxième position | Tout le lot est annulé, y compris la première nouvelle référence. |
| Palette de 240 bouteilles, casier de 24 | 10 palettes reçues = 2 400 bouteilles; 2 casiers vendus = 48 bouteilles; reliquat de 2 352. Le prix propre au casier est appliqué en caisse. |
| Rouleau de 98,3 m, vente de 12,75 m | Stock restant : 85,55 m, sans arrondi intermédiaire. |
| Équivalence de la palette modifiée après achat | Les achats futurs utilisent la nouvelle équivalence; la réception historique conserve sa conversion d’origine. |
| Téléphone et tablette, clavier ouvert, orientations portrait et paysage | Le parcours reste lisible et déroulable; vérifier barre supérieure, retour, erreurs et accessibilité des tuiles. |

Les contrôles locaux couvrent le moteur de calcul et les raccordements statiques mais ne remplacent pas cette recette sur appareil.
