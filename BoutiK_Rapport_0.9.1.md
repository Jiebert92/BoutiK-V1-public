# BoutiK 0.9.1 - Refonte UX, bloc 4

## Conditionnements par variante
- Chaque variante du brouillon multi-variantes possède maintenant une collection de conditionnements d'achat, et non plus un seul couple quantité/conditionnement.
- Chaque conditionnement d'achat a sa quantité propre.
- Ajout/retrait de conditionnements directement dans la carte de la variante.
- Le choix du conditionnement réutilise le moteur universel `Choisir / valeur sélectionnée + loupe + bouton +`.

## Achat et vente dissociés
- La carte sépare visuellement `J’achète en` et `Je vends en`.
- Les présentations proposées à la vente sont sélectionnables indépendamment des présentations d'achat.
- Un nouveau conditionnement peut être créé depuis la même carte sans revenir en arrière.

## Conversion
- Lorsqu'une variante possède plusieurs conditionnements d'achat, la carte demande explicitement s'ils représentent le même stock et doivent être reliés par conversion.
- Le réglage détaillé des ratios reste rattaché au moteur déterministe déjà présent dans le catalogue afin d'éviter un deuxième moteur concurrent.

## Persistance achat
- `MultiVariantPurchaseInput` reçoit maintenant toutes les présentations d'achat de chaque variante.
- L'enregistrement groupé transmet donc N variantes × N conditionnements avec leurs quantités natives.

## Étape suivante
Raccorder les choix `Je vends en` à la persistance des formats de vente et rendre le réglage des ratios graphique dans le parcours, par exemple `1 ballot = 12 cartons`, `1 carton = 24 pièces`, sans dupliquer le moteur de conversion existant.
