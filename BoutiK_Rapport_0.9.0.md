# BoutiK 0.9.0 - Refonte UX, bloc 3

## Brouillon multi-variantes raccordé
- Le constructeur graphique ne renvoie plus les variantes une par une : il transmet la sélection complète au parcours d'achat.
- `PurchaseWizard` accepte maintenant une collection de variantes tout en conservant la compatibilité avec le flux mono-variante existant.
- Chaque variante du lot possède sa propre carte avec quantité achetée et conditionnement.
- Le lot et le fournisseur restent communs au même achat, conformément au modèle d'approvisionnement.

## Persistance
- Ajout de `MultiVariantPurchaseInput`.
- Ajout d'une commande repository `createVariantPurchases` pour enregistrer dans une même opération les variantes choisies et leurs lignes d'achat natives.
- L'historique distingue la création de chaque variante et conserve son index dans l'achat groupé.

## UX
Le parcours est maintenant : Produit -> caractéristiques -> valeurs -> combinaisons réellement achetées -> cartes de variantes -> quantité + conditionnement par variante.

## Prochain bloc
Refonte du conditionnement : plusieurs conditionnements par variante, création/réutilisation du type, quantité par conditionnement, puis relations de conversion et séparation `J'achète en` / `Je vends en`.

## Vérification
La compilation complète reste non exécutable dans cet environnement tant que le wrapper Gradle 9.1.0 n'est pas présent localement ; le réseau est indisponible pour son téléchargement. Le contrôle de compilation devra donc être exécuté sur l'environnement Android du propriétaire.
