# BoutiK 0.8.6 | Filtres de commandes

Point de contrôle cumulatif : base 0.8.5, version Android 96. Les rapports précédents restent dans le ZIP.

## Livré
- Approvisionnement → Commandes : ajout du filtre Date de commande, avec saisie et calendrier existants, et du filtre Article ou variante, fondé sur le libellé enregistré sur la ligne de commande.
- Les cinq filtres sont cumulables : date, fournisseur, lot, article ou variante, statut de réception. Si un lot et un article sont sélectionnés, une même ligne doit satisfaire les deux critères. Le filtre date porte sur le jour enregistré de la commande, pas sur sa date de réception.
- Le compteur et l’effacement global prennent en compte les nouveaux filtres. Une date invalide n’affiche pas une liste non filtrée; le champ date permet de la corriger.
- Aucun changement aux écritures de stock, aux règles de réception, au schéma ou à la navigation.

## Vérifications
12 assertions JVM sur la logique utilisée par l’écran, dont les dates avec horodatage et les lots/articles sur des lignes différentes. 12 contrôles de régression du journal réussis. L’intégrité du ZIP et l’identité de sa copie intégrée au HTML sont vérifiées.

La compilation Android est bloquée par le téléchargement de Gradle (`UnknownHostException`). Aucun APK n’est inclus et l’interface n’a pas été essayée sur appareil. Ce livrable couvre les filtres de Commandes, pas la refonte globale.

## Recette Android
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Sur téléphone et tablette : choisir une date via le calendrier, vérifier une date saisie invalide, puis sélectionner un lot et un article qui figurent sur deux lignes différentes (la commande doit disparaître). Choisir ensuite un article du lot, replier le panneau et vérifier le compteur, puis effacer les critères et vérifier le retour de la liste complète.
