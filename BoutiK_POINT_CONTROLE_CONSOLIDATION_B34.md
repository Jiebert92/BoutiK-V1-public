# BoutiK : consolidation cumulative, blocs 3 et 4

Base : livraison blocs 1 et 2, préservée. Application 0.5.3-CONSOLIDATION-B34, code 68. Schéma 23 inchangé. Aucune donnée de production à migrer.

## Bloc 3 : conditionnements, réception et stock
- Les nouvelles commandes suivies enregistrent un groupe d'achat distinct par combinaison SKU et conditionnement saisi. Le lot, la commande, le fournisseur et le ratio de conversion figé restent liés. Les commandes existantes ne sont pas réinterprétées.
- La fiche de réception affiche commandé, reçu et restant, et accepte le conditionnement commandé lorsqu'il est convertible exactement. Elle retombe sur l'unité de stock si le restant n'est pas représentable dans ce conditionnement. Le dépôt conserve les mouvements, les contrôles d'excédent et l'audit existants.
- Commandes : recherche par référence, date ISO, fournisseur, lot, produit/variante ou conditionnement et filtre par statut de réception. La création reste en dehors de cette liste. Lots reçus exige toutes les lignes entièrement reçues, sans assimiler réception physique et conformité.
- Le parcours d'article distingue achat et vente; les conditionnements de vente activés exigent un ratio déterministe. En caisse, la fiche article convertit la quantité avant de composer le panier; les sources de même SKU, unité et prix sont consommées en priorité par date de péremption. Le panier et le reçu affichent encore l'unité de stock. L'achat direct conserve sa réception agrégée par article.

## Bloc 4 : prix, paiement et frais
- Paiement séparé de l'éditeur de conditionnement. Commande suivie : prix et frais spécifiques par groupe ou montant fournisseur global, ventilé sur tous les groupes par quantité de même unité ou coefficients manuels. Le coût en monnaie boutique est réconcilié par le moteur CostEngine après conversion du montant global. Le paiement réel reste distinct de l'acquisition.
- Une fois une réception enregistrée sur un lot, les répartitions existantes ne sont plus recalculées automatiquement. Un frais tardif est enregistré comme une source de coût supplémentaire, ventilée et auditée à sa date de saisie sans mouvement de stock ni paiement fictif. Les ventes existantes ne sont pas réécrites par cette commande.
- Restent ouverts : méthodes guidées poids/volume et valeur de référence pour le prix global, présentation du conditionnement vendu sur la facture, suppression/contrepassation d'une charge publiée, validation des marges historiques et comportement détaillé de l'achat direct. Les reliquats de la livraison B12 restent consignés dans son point de contrôle.

## Vérification et recette
- 18 tests locaux ciblés réussis (CostEngine, CatalogPolicy, StockPolicy et transversal R1). Les nouveaux branchements ont été vérifiés statiquement. Android Gradle et la recette sur appareil n'ont pas été exécutés; aucun APK fourni.
- Ouvrir `Opaline_DEV/android-client`, JDK 17 et SDK 36. Lancer `./gradlew :app:assembleDebug` ou `gradlew.bat :app:assembleDebug` sous Windows.
- Essais à exécuter : une commande sur un lot et deux conditionnements du même SKU; recevoir 60 puis 40 sur un groupe de 100 et vérifier que l'autre groupe reste ouvert; vendre 2 casiers de 12 puis 3 bouteilles et confirmer un retrait de 27 unités; ventiler un total non divisible puis ajouter un frais tardif et vérifier qu'aucun paiement n'est émis. Refaire avec des droits vendeur et sur tablette.
