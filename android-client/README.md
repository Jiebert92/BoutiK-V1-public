# Multi-Commerce · CP-CONST03
**Sources natives cumulatives, compilation Android non validée. Aucun APK inclus.**

Lire d’abord PROJECT_MASTER_CP-CONST03.md, puis GUIDE_REPRISE_CP-CONST03.md.
Cette tranche ajoute aux sources Kotlin les clients, le crédit plafonné, les relevés, les règlements et les reçus, sans modifier la référence Opaline.

## Preuves
90 tests Python/SQLite réussis ; contrôles statiques SQL/XML/ressources réussis.
24 tests instrumentés Android et 5 tests unitaires Kotlin fournis, non exécutés.
Gradle et SDK Android requis absents dans l’environnement de remise : voir BUILD_STATUS_CP-CONST03.json.

## Organisation
- android-client : projet natif et tests à compiler.
- risk-prototype : banc de risques Python/SQLite, pas moteur exécuté par Android.
- design : référence visuelle conservée.
- history/continuity : documents historiques, pas état actif.
- validate_sources.py : contrôles disponibles sans SDK.
- build_gate.py : porte de compilation explicite.

Usage de recette uniquement. Identité locale de test, pas de sécurité ou de synchronisation de production.
