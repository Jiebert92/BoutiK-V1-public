# BoutiK 0.8.4 | Retraits dans le journal

Base cumulative : 0.8.3. Code Android 94. Sources pour recette.

## Correction livrée
Dans Réglages → Journal des modifications → Archives et retraits, les événements de retrait de photo et de document apparaissent désormais sous les libellés « Photo retirée » et « Document retiré ». Le filtre fonctionne aussi sur les entrées historiques déjà enregistrées. Les événements existants du filtre restent inclus. Les droits, les écritures métier, le schéma SQLite et la navigation sont inchangés.

## Contrôles
- 12 contrôles ciblés du journal réussis (10 SQLite, 2 vérifications statiques). Les deux nouveaux tests vérifient les retraits avec et sans autres filtres, l’isolement entre établissements, la période, le dossier et la pagination.
- La suite cumulative a été interrompue au délai d’exécution : aucun verdict global.
- `:app:assembleDebug` s’est arrêté avant compilation au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucun APK ni essai sur appareil. La refonte globale n’est pas déclarée terminée.

## Recette Android
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Dans une boutique de test, retirer une photo et un document. Ouvrir le journal comme propriétaire, sélectionner « Archives et retraits », puis vérifier les deux libellés. Appliquer une période et vérifier que les retraits d’un autre établissement ne sont pas visibles.
