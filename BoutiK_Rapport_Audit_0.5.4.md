# BoutiK 0.5.4 | Corrections, audit et nettoyage

**Statut : livraison de sources pour recette, pas une version qualifiée pour le déploiement.** Projet cumulatif issu de 0.5.3, code de version 69. Schéma commercial 23 conservé. Aucun APK n'est livré.

## Actions réalisées

| Domaine | Modification | Contrôle et limite |
|---|---|---|
| Commande et achat direct | Chaque conditionnement constitue son propre groupe. En achat direct, une livraison conforme utilise les quantités prévues; en cas d'écart, on renseigne reçu, refusé et à décider, et le système calcule accepté. Un groupe non livré ne crée pas de réception ni de mouvement. | Contrat et branchements relus; essais Android à faire. |
| Prix et coûts | Montant global réconcilié dans la monnaie boutique. Ventilation par quantité compatible, coefficients, poids, volume ou valeur de référence. La clé et les poids sont journalisés avec la demande. Aperçu de la part de chaque groupe. Les prix détaillés et les frais spécifiques restent distincts du paiement. | Moteur Java exécuté pour un total de 101 réparti en 67 + 34; vérifier le scénario complet dans l'application. |
| Charges | Retrait avec motif et vérification de révision. Si les ventilations existent, leurs sources sont neutralisées sans effacer l'audit; aucun encaissement, décaissement ou mouvement de stock n'est ajouté par ce retrait. | Branchements vérifiés; l'affichage des marges historiques doit être testé avec une vente existante. |
| Stock et vente | Refus d'un conditionnement qui n'est plus actif/chargé; exclusion des approvisionnements expirés du regroupement en caisse. | Le calcul de conversion 2 casiers de 12 + 3 unités est vérifié sur le moteur. Le reçu et le panier restent exprimés en unités de stock. |
| Justificatifs | Reprise d'une pièce après fermeture du brouillon; chiffrement AES-GCM associé à la boutique, au compte, au parcours et à l'opération; stockage hors sauvegarde et suppression à la confirmation ou à l'abandon. | Vérification statique; essai du Keystore, caméra et redémarrage sur appareil nécessaire. |
| Purge | Suppression de l'ancien assistant de commande orphelin, de ses branchements et de la méthode de dépôt autonome capable de créer un lot vide. Conservation du parcours d'achat lancé depuis le catalogue, encore référencé, et des migrations, tests et preuves historiques. | Contrôle automatique d'absence de références Kotlin aux symboles retirés. |

## Vérifications exécutées

- **30 tests ciblés réussis** (scénarios métier JVM, schémas SQLite et contrôles de branchement). Le scénario de réception 100 → 60 → 40 et le rejet d'un dépassement ont été exécutés sur le moteur Java; ce n'est pas un test de l'écran ou de la base Android.
- Suite large lancée sur les deux états. Les assertions anciennes, dépendances absentes et vérifications non exécutées ne sont pas comptées comme succès.
- Version 0.5.3, résultat de la suite large : `15 failed, 593 passed, 36 skipped, 752 subtests passed in 115.05s (0:01:55)`.
- Version audit : la campagne large avait été lancée, mais aucun bilan final n’était disponible à la clôture de ce rapport. Ne pas déduire une absence de régression des seuls tests ciblés.
- Le parseur Kotlin `tree_sitter` et les tests qui en dépendent ne sont pas disponibles ici. Des assertions historiques de version et de structure échouaient déjà sur 0.5.3; elles n'ont pas été assouplies pour faire passer l'audit.
- Tentative `:app:assembleDebug` bloquée au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucune compilation Android réussie et aucune exécution sur téléphone ou tablette.
- Le ZIP a été vérifié et son contenu binaire est identique à celui embarqué dans l'enveloppe HTML.

## Reliquats explicites

1. Afficher les conditionnements commerciaux sur facture et panier sans perdre l'unité comptable, y compris lorsqu'une vente prélève plusieurs sources.
2. Harmoniser les sélecteurs hors des écrans traités et valider les fiches variantes, les états tablette et les parcours par rôle. La purge porte sur les chemins dont l'inutilité a été démontrée, pas sur une analyse d'accessibilité exhaustive de l'ensemble des ressources.
3. Les nouvelles clés poids/volume/valeur de référence s'appliquent **au prix global**. L'écran de charge commune conserve ses modes précédents (valeur d'achat, quantité, parts égales); le moteur sait représenter d'autres clés mais elles ne sont pas exposées dans cet écran.
4. Recette Android, contrôles financiers d'intégration (marge historique et frais tardifs, devises et arrondis), test des droits et du rejeu, et suite de non-régression entièrement qualifiée. Ne pas valider l'ensemble en se fondant sur ce rapport seul.

## Recette à faire dans l'ordre

1. Dans `Opaline_DEV/android-client`, utiliser JDK 17 et Android SDK 36, synchroniser et lancer `./gradlew :app:assembleDebug` (Windows : `gradlew.bat :app:assembleDebug`).
2. Sur une installation d'essai, créer un lot avec un fournisseur et deux conditionnements, joindre une pièce, fermer le brouillon puis rouvrir. Vérifier que la pièce est présente et qu'elle suit la commande après enregistrement.
3. Réceptionner 60 puis 40 sur un groupe de 100. Vérifier le restant, l'autre groupe, l'absence de sur-réception et l'entrée du lot dans Lots reçus seulement après la dernière ligne. Refaire en achat direct avec un groupe non livré.
4. Vendre deux casiers de 12 et trois bouteilles. Vérifier 27 sorties, la correspondance du prix et l'impossibilité de prendre du stock périmé.
5. Ventiler un prix de 101 selon le poids 2:1. Réceptionner, vendre, ajouter puis retirer un frais tardif : comparer le journal, les coûts actifs, la caisse et la marge de l'ancienne vente.
6. Rejouer ces parcours sur smartphone/tablette et avec un rôle vendeur; vérifier les messages d'erreur, les droits et l'absence de double opération.

## Fichiers de code modifiés

- `build.gradle.kts`
- `CatalogScreens.kt`
- `LocalCommerce.kt`
- `MainActivity.kt`
- `PurchaseWizard.kt`
- `SupplyCheckpoint.kt`
- `SupplyJourney.kt`
- `SupplyJourneyState.kt`
- `PurchaseOrderWizard.kt` : supprimé.
- `tools/test_consolidation_audit.py` : scénarios de non-régression ajoutés.
