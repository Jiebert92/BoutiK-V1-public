# BoutiK — Refonte totale — Blocs 1/6 et 2/6

## Statut
- Bloc 1/6 : traité dans le code source, avec audit transversal des sélecteurs et actions partagées.
- Bloc 2/6 : traité dans le catalogue et le constructeur de variantes.
- Compilation Android complète : non exécutable ici car le wrapper Gradle 9.1.0 n'est pas en cache et l'environnement n'a pas accès à services.gradle.org. Cette limite ne doit pas être confondue avec une validation de compilation.

## Bloc 1 — Fondations UX universelles
1. `CatalogChoice` et `SearchCreateChoice` portent la règle unique : grande zone tactile, `Choisir` à vide, valeur sélectionnée dans la pilule, loupe permanente et `+` séparé lorsqu'une création est autorisée.
2. Les dialogues de choix affichent recherche + loupe et `+` sans retour arrière.
3. Suppression de la répétition de la valeur sélectionnée sous la pilule.
4. Audit de source : aucune troisième implémentation littérale `Text("Choisir")` n'est tolérée en dehors des composants partagés.
5. `JourneyInfo` et `JourneyActions` restent les primitives communes pour ⓘ et ⋮ ; ajout d'une carte `JourneyEntityCard` pour homogénéiser les fiches Produit/Variante au fur et à mesure des parcours.
6. Les écrans déjà branchés sur `CatalogChoice` / `SearchCreateChoice` héritent de la règle sans réimplémentation : fournisseurs, type fournisseur, filtres commandes, transferts, recettes, caisse, catalogue, approvisionnement et conditionnements.

## Bloc 2 — Produit, caractéristiques et variantes
1. La recherche Catalogue au niveau Produit ne recherche plus dans le libellé enrichi de la variante. Elle travaille sur la fiche produit/famille et ses alias.
2. La liste Produit est regroupée par fiche produit et affiche le nombre de variantes, au lieu de présenter chaque combinaison comme un Produit.
3. Le titre d'une fiche sélectionnée est le nom du Produit ; les combinaisons restent dans la section Variantes.
4. Le formulaire Produit ne demande plus une « unité de stock » métier prématurée. La base technique `pièce` est temporairement interne lors d'une nouvelle fiche et le moteur de conditionnement/conversion du bloc 3 déterminera l'unité de référence utile.
5. Le constructeur graphique permet de choisir les caractéristiques, puis plusieurs valeurs, puis les combinaisons réellement achetées.
6. Couleur utilise des pastilles de couleur ; tailles/pointures/matières et autres valeurs utilisent des cartes/chips tactiles.
7. Caractéristiques proposées : Couleur, Taille, Pointure, Matière, Capacité, Stockage, Parfum, Saveur, Modèle, Segment, plus une caractéristique personnalisée.
8. Les valeurs préchargées et celles du référentiel de la boutique sont réutilisées.
9. La combinaison est indépendante du Produit : le Produit ne devient pas un résultat du type `Produit · Noir · M` dans la recherche Produit.
10. Garde UX contre l'explosion combinatoire : au-delà de 200 combinaisons, la validation est bloquée et l'utilisateur doit réduire la sélection.
11. Le constructeur transmet toutes les variantes sélectionnées au brouillon d'achat multi-variantes existant. Le raccordement détaillé des conditionnements fait partie du bloc 3, pas du bloc 2.

## Vérifications exécutées
- Audit statique `audit_blocs_1_2.sh` : réussi.
- 90 fichiers Kotlin contrôlés contre la corruption NUL.
- Nombre d'implémentations littérales `Text("Choisir")` hors composants : 0.
- Test JUnit ajouté pour l'identité déterministe des variantes et la disponibilité des valeurs préchargées. Exécution JUnit non possible ici sans distribution Gradle locale.
- Tentative Gradle antérieure : bloquée avant compilation par `UnknownHostException: services.gradle.org` au téléchargement de Gradle 9.1.0.

## Frontière avec le bloc 3
Le bloc 3 reprend exclusivement : conditionnements, multiples présentations par variante, conversions, unité de référence, formats de vente et leur persistance. Les blocs 1 et 2 ne doivent plus être rouverts sauf anomalie de compilation/recette démontrée.
