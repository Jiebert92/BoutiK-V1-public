# BoutiK 0.8.8 - Refonte UX, bloc 1

## Directive verrouillée
- Tout sélecteur de recherche affiche une grande pilule `Choisir` tant qu'aucune valeur n'est sélectionnée.
- Une valeur sélectionnée remplace `Choisir` dans la pilule. Elle n'est plus répétée sous le composant.
- La loupe reste visible en permanence à droite dans la pilule de sélection et dans le champ de recherche du dialogue.
- Le bouton `+` reste distinct, à droite du sélecteur et à droite de la recherche, lorsqu'une création contextuelle est autorisée.
- Le `+` ne remplace jamais la loupe.
- La référence visuelle de la refonte reste `Designer (6).png`.

## Développement réalisé dans ce bloc
- `CatalogChoice` mis à jour selon cette règle.
- `SearchCreateChoice` mis à jour selon la même règle afin de commencer la généralisation aux parcours d'approvisionnement et filtres.
- Les valeurs choisies sont désormais intégrées au champ principal au lieu d'être affichées en dessous.
- Zone tactile minimale portée à 48 dp pour les sélecteurs modifiés.

## Bloc suivant
Refondre la création Produit -> caractéristiques -> variantes sous forme de constructeur visuel : sélection des caractéristiques, sélection multiple de valeurs, nuancier pour les couleurs, grilles pour les tailles, puis composition explicite des variantes avant les conditionnements.
