# Compilation et preuves natives · CP-CONST04

## Statut
Aucun build Android réussi, aucun APK, aucun test Kotlin ou Android exécuté ne sont revendiqués. Le précontrôle local a retourné BLOCKED : Gradle 9.1.0 indisponible. Le workflow est fourni mais n'a pas été déclenché.

## Prérequis conservés
AGP 9.0.1, Gradle 9.1.0, JDK 17, SDK Android 36 et Build Tools 36.0.0. `ANDROID_HOME` ou `ANDROID_SDK_ROOT` doit désigner le SDK. Le projet reste un prototype non-production.

## Commandes prévues
Depuis la racine du contenu CP-CONST04 :

```sh
python3 tools/native_gate.py --phase build
python3 tools/native_gate.py --phase connected
```

La seconde commande nécessite un émulateur ou appareil démarré et autorisé. Elle exige une phase build PASS pour la même empreinte des sources.

Le workflow `.github/workflows/android-native.yml` automatise l'installation des outils, le build et les tests sur émulateur. Pour être détecté, le contenu de CP-CONST04 doit constituer la racine du dépôt. Aucun dépôt n'a été créé et aucune source n'a été envoyée. Les actions tierces sont référencées par version majeure ; leur revue et leur épinglage par SHA immuable restent recommandés avant une utilisation de production.

## Critères de passage
- Build APK debug et compilation de l'APK de tests.
- Tests JVM et lint sans erreur.
- Rapports XML présents, au moins un test réel, zéro échec/erreur/test ignoré.
- APK contenant AndroidManifest.xml et classes.dex ; SHA-256 enregistré.
- Tests instrumentés réussis pour les mêmes sources.
- Journaux et rapports conservés même en cas d'échec.

PASS signifie uniquement que la phase concernée est passée, pas que l'application est homologuée ou prête pour la production. Le contrôleur vérifie les sorties de la chaîne locale ; il ne fournit pas une attestation cryptographique signée par un tiers.

## Wrapper
Le lanceur gradlew hérité n'est pas un wrapper complet : son JAR officiel n'est pas inclus. La chaîne utilise une installation explicite de Gradle 9.1.0. Aucun binaire non vérifié n'est ajouté. Un vrai wrapper avec somme de contrôle officielle reste à générer sur une machine équipée.

## Corrections et tests ajoutés
- Longueur de saisie bornée avant conversion ; exposants refusés pour les quantités.
- Validation du brouillon avant remplacement de la version précédente, sans réservation de stock.
- Dix tests JVM et six tests Android écrits, non exécutés ici.
- Les tests Android ajoutés couvrent le rejeu après réouverture SQLite, le brouillon après échec, le brouillon invalide, son effacement et l'isolation acteur/magasin. Ils ne constituent pas une recette UI complète.

## Sources techniques
- [Compatibilité AGP 9.0.1](https://developer.android.com/build/releases/agp-9-0-0-release-notes)
- [Sécurité Gradle](https://docs.gradle.org/current/userguide/best_practices_security.html)
- [Sommes de contrôle officielles](https://gradle.org/release-checksums/)
