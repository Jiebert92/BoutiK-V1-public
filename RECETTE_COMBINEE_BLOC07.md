# RECETTE COMBINÉE · Multi-Commerce — version 24 (Bloc 7)

**Cette liste remplace toutes les listes de vérification précédentes** (Blocs 2 à 6).
Le seul fichier à installer est **`MultiCommerce-Client-BLOC07-debug.apk`** (version 24).
Les anciennes listes et les anciens fichiers d'installation sont obsolètes : ne les utilise plus.

« Recette » = la liste des vérifications à faire sur ton téléphone pour valider la version.

## Avant tout
1. Installe le fichier **par-dessus** l'application existante, **sans désinstaller** (désinstaller effacerait tes données de test chiffrées).
2. Fais-le d'abord sur des **données sans importance**.
3. Ouvre l'application : elle doit démarrer normalement, te demander ton code, et retrouver tes magasins, produits, stock et ventes existants. La base de données passe à la version 8 pendant cette première ouverture — c'est LE point critique : si quelque chose casse, c'est là.
4. Après cette mise à jour, n'essaie plus d'ouvrir l'application avec un ancien fichier d'installation.

## Socle (à revérifier rapidement)
5. Connexion par code PIN et par mot de passe ; verrouillage et déverrouillage.
6. Créer un produit, un approvisionnement, recevoir la marchandise : le stock augmente.
7. Vendre en espèces : le stock baisse, la caisse du jour reflète la vente, la facture s'affiche.
8. Fermer la caisse en fin de journée : l'écart éventuel est demandé avec un motif.

## Blocs 4 à 6 (si pas encore testés)
9. **Coûts** : saisir un frais d'achat (transport) et le répartir sur les produits ; vérifier le prix de revient calculé.
10. **Stock** : isoler un produit cassé (« à statuer »), puis décider : perte confirmée ou réintégration.
11. **Transfert** : envoyer des produits d'un magasin à l'autre ; le second magasin accepte et reçoit ; vérifier les quantités des deux côtés.
12. **Vente avancée** : négocier un prix différent du catalogue (le catalogue ne change pas) ; payer en deux moyens (espèces + Mobile Money) ; vendre à crédit à un client sous son plafond.
13. **Retour** : reprendre un article vendu ; l'avoir se calcule au prorata ; choisir quarantaine ou remise en vente.
14. **Réservation** : réserver un produit avec un acompte ; le stock disponible baisse ; au retrait, l'acompte est déduit une seule fois.

## Bloc 7 (nouveau)
15. **Choisir le métier** de ton magasin test dans les réglages (bar-restaurant, quincaillerie, mode, high-tech, alimentation) et vérifier que les écrans métier apparaissent.
16. **Bar & Restaurant** : créer des tables, ouvrir une séance, ajouter des consommations, servir, puis régler ; tester la consigne d'une bouteille (plein rendu / vide gardé).
17. **Quincaillerie** : vendre une découpe (ex. 2,5 m d'un rouleau) ; le reliquat est signalé, la chute part « à statuer », rien n'est perdu automatiquement.
18. **Mode** : ouvrir une fiche produit, ajouter collection/matière/code-barres et une photo depuis la galerie ; la photo reste visible après fermeture et réouverture de l'application.
19. **High-Tech** : enregistrer un téléphone avec son numéro IMEI (15 chiffres) ; essayer de saisir le même IMEI deux fois : refusé. Vendre l'unité : l'IMEI et la garantie apparaissent sur la facture.
20. **Alimentation** : recevoir un produit avec une date de péremption proche ; vérifier qu'il est proposé en premier à la vente (règle du « premier périmé, premier sorti ») et qu'un produit périmé n'est jamais vendable.

## En cas de problème
Note l'écran exact, ce que tu as tapé et ce qui s'est passé (ou ce qui ne s'est pas passé), et envoie-le-moi : je retracerai dans le code.
