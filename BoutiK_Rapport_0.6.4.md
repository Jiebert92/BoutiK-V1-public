# BoutiK 0.6.4 | Réservations et service en salle

Version cumulative, code 74, issue du ZIP 0.6.3. Livraison des sources pour recette. Schéma SQLite, volet latéral, barre haute, règles d'acompte et de paiement conservés.

## Appliqué

- **Réserver depuis le panier.** Le dépôt valide les conditionnements actifs et les quantités avant la réservation. Il conserve le choix commercial dans le résultat transactionnel de la réservation. La fiche transmet ces données à la caisse et le dépôt les reprend depuis la réservation réellement enregistrée. Une mise à jour du libellé ou du ratio du catalogue ne réécrit pas le choix déjà réservé. L'acompte, l'annulation, la libération du stock et les droits suivent les règles existantes. Les anciennes réservations restent lisibles en unité de stock.
- **Service en salle.** La saisie de commande affiche les conditionnements de vente déterministes de l'article et la conversion en unités de stock. La prise de commande utilise encore l'approvisionnement sélectionné; pas de prélèvement automatique multi-lots en salle. La conversion est revérifiée dans le dépôt. La navigation interne du module reprend les tuiles compactes.
- **Règlement de salle, individuel ou groupé.** La projection de facture est reconstruite à partir des lignes effectivement servies, non d'une quantité commerciale saisie de nouveau. Elle affiche le conditionnement lorsqu'il est entièrement réglé sur la facture. Si seule une partie du conditionnement figure sur le règlement, elle affiche la quantité de stock correspondante. Le passage au règlement ne débite pas une seconde fois les quantités déjà consommées au service.
- **Encaissement et facture.** La fusion des lignes de caisse conserve les sélections commerciales. Les factures reprennent la présentation écran/PDF de la 0.6.3 sans remplacer les montants comptables ni recalculer l'acompte.

## Vérification

- 44 contrôles locaux réussis. Les trois contrôles ajoutés pour ce lot vérifient les branchements du code, pas l'exécution des parcours Android. Les contrôles précédents incluent scénarios JVM et vérifications statiques. ZIP testé et identité binaire confirmée avec le contenu du HTML.
- `:app:assembleDebug` bloqué avant compilation au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucun APK et aucune recette Android. Ouvrir `Opaline_DEV/android-client` avec JDK 17 et SDK 36.

## Recette prioritaire

1. Réserver deux casiers prélevés sur deux lots et enregistrer un acompte. Rouvrir la réservation, éventuellement désactiver le format entretemps, encaisser le solde. Vérifier la quantité débitée, l'acompte utilisé une seule fois et le libellé de la facture/PDF.
2. Commander en salle un format de vente, servir puis régler la commande. Vérifier les lignes par place, le routage de préparation et le stock au service puis après paiement. Refaire en paiement groupé, en règlement partiel et avec une commande ancienne sans métadonnées.
3. Vérifier qu'une réservation annulée libère seulement le stock non vendu et que la vente directe continue à traiter un panier mixte casier + vrac.

## Non déclaré terminé

Le tarif catalogue autonome par conditionnement n'est pas ajouté : les montants continuent d'être déterminés par le prix en unité de base et les règles de négociation existantes. Les offres composites du module Bar & Restaurant conservent leur chemin distinct. Aucun changement de design universel dans les formulaires spécialisés ni de généralisation supplémentaire de +, i et des menus contextuels. La validation sur appareil et le déploiement ne sont pas déclarés terminés.
