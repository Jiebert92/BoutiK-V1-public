# Multi-Commerce · CP-CONST04

**Sources de prototype non-production. Aucun APK compilé dans cette remise.**

Commencer par `PROJECT_MASTER_CP-CONST04.md`, puis `BUILD_NATIVE_CP-CONST04.md`.

Cette remise cumulative conserve le socle CP-CONST03 et la référence Opaline. Elle ajoute une validation des entrées/brouillons, seize tests natifs écrits mais non exécutés et une chaîne de compilation/test automatisable.

## État vérifié
96 tests Python passent : 90 pour le moteur de référence et 6 pour le contrôleur de preuves. La chaîne native s'arrête sur `GRADLE_9_1_0_NOT_AVAILABLE`. Les tests Python ne valident pas la compilation Android.

## Dossiers
- `android-client/` : projet Android natif.
- `tools/` : contrôle de preuves natives et tests de ce contrôle.
- `.github/workflows/` : workflow CI proposé, non déclenché.
- `risk-prototype/` : référence métier Python.
- `evidence/CP-CONST04/` : journaux de cette remise.
- `history/` : anciennes remises et checkpoints, non actifs.

Les fichiers HTML hérités sont des références visuelles ou des remises historiques, pas des versions Android compilées.
