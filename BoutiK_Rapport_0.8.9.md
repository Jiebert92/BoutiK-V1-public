# BoutiK 0.8.9 - Refonte UX, bloc 2

## Constructeur graphique de variantes
- Ajout de `VariantVisualBuilder.kt`.
- Étape 1 : choix graphique et multisélection des caractéristiques (Couleur, Taille, Pointure, Matière, Segment, ou caractéristique personnalisée).
- Étape 2 : sélection multiple des valeurs réellement achetées.
- Couleurs représentées par des pastilles de couleur ; tailles/pointures/matières restent des cartes tactiles lisibles.
- Ajout local d'une nouvelle valeur depuis chaque caractéristique sans quitter le constructeur.
- Étape 3 : calcul des combinaisons possibles puis sélection explicite des variantes réellement achetées.
- Action `Tout sélectionner` disponible pour les achats couvrant toutes les combinaisons.
- Une combinaison validée reste un ensemble d'attributs de variante. Le produit n'est pas pollué par les caractéristiques.

## Intégration
- Dans la section Variantes d'une fiche produit, l'action principale devient `Créer des variantes` et ouvre le constructeur graphique.
- L'ancien éditeur unitaire est conservé temporairement comme `Création rapide · 1 variante` pour éviter de casser un flux existant pendant la migration.
- Les valeurs préchargées de `CatalogPresets` et les valeurs de référentiel déjà existantes sont réutilisées.

## Limite du bloc
Le branchement persistant multi-variantes vers plusieurs assistants d'achat doit être consolidé au bloc suivant : la structure visuelle sait produire N variantes, mais l'ancien `PurchaseWizard` reste mono-variante. Le prochain bloc remplace ce dernier point par un brouillon multi-variantes, puis rattache les conditionnements et quantités à chaque variante.
