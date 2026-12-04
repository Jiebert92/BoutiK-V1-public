# BoutiK 0.6.9 | Réservations et journal

Sources cumulatives depuis la 0.6.8, code 79. Livraison pour recette, pas de déploiement. Volet latéral, barre haute, schéma, prix et format de facture inchangés.

## Appliqué
- Clients → Réservations : cartes avec état en français, date de retrait et acompte; ⓘ affiche la fiche et les conditionnements enregistrés, une seule fois par sélection commerciale. ⋮ propose les changements d’état applicables et une annulation explicite avec motif. L’écran ne propose de déclarer expirée qu’une réservation dont la date de retrait est passée.
- Le dépôt valide l’état et la révision avant toute modification. Une réservation ouverte peut être annulée ou déclarée expirée; seules les réservations annulées ou expirées peuvent passer à remboursée. Une nouvelle commande ne peut pas répéter l’annulation ou le remboursement ni rouvrir un état final. Le rejeu exact de la même opération conserve la réponse déjà stockée. Les vérifications existantes de caisse ouverte, d’avance disponible et de droits restent en place. L’annulation ne rembourse pas automatiquement l’acompte et la libération de stock conserve le traitement des articles expirés.
- Le journal du propriétaire comporte un filtre Réservations basé sur les événements réels de création et de changement d’état, avec le motif et les champs stockés avant/après. La collecte via la vente continue d’être tracée par le parcours de vente existant; elle n’est pas ajoutée à ce filtre.

## Vérification
- 56 contrôles locaux réussis. Les deux nouveaux contrôles exécutent la matrice des transitions de la classe Java de production (81 couples) et vérifient le placement de la garde avant les écritures. Aucun test de bout en bout exécuté sur appareil.
- `:app:assembleDebug` bloqué avant compilation au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucun APK. Projet : `Opaline_DEV/android-client`.
- ZIP vérifié et identique au ZIP encapsulé en HTML. Les rapports antérieurs restent dans le ZIP.

## Recette prioritaire
1. Réserver un conditionnement avec un acompte, vérifier la carte et les détails, annuler avec un motif. Vérifier la libération du stock une seule fois et l’absence de remboursement automatique.
2. Avec les droits et la caisse nécessaires, rembourser l’acompte; vérifier que l’action n’est plus disponible après confirmation et que le journal est filtrable. Refaire en lecture seule et avec une réservation déjà retirée.
3. Contrôler une autre réservation menée jusqu’à l’encaissement et la facture, ainsi qu’une expiration avant et après la date prévue.

## Reste ouvert
Compilation et recette Android; généralisation des retraits journalisés aux autres entités et brouillons et revue des derniers sélecteurs spécialisés. Cette version ne clôt pas la refonte globale.
