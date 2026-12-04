# BoutiK 0.8.5 | Filtres de commandes

Point de contrôle : base cumulative 0.8.4, code version 95.

## Livré pour recette
Dans Approvisionnement → Commandes, une section Filtres repliable regroupe Fournisseur, Lot et Statut de réception. Le compteur demeure visible quand le panneau est replié. La recherche libre reste accessible, notamment pour la date. Les listes sont tirées des commandes chargées, pas du catalogue actif. Une seule action efface la recherche et les filtres. Les lots sont filtrés par référence ou, en son absence, par la valeur enregistrée sur la ligne. Le fournisseur est filtré par nom enregistré, pas par identifiant fournisseur.

Aucune modification de la réception, du stock, du schéma, du volet latéral ou de la barre supérieure. Pas de nouveau sélecteur de date dédié. La refonte globale n’est pas déclarée complète.

## Validation
12 contrôles de régression du journal réussis. Vérification statique du câblage des filtres et intégrité de l’archive. Compilation bloquée au téléchargement de Gradle. Aucun APK livré ni essai sur appareil. Les nouveaux filtres restent à valider dans l’interface Android.

## Recette prioritaire
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Dans Approvisionnement → Commandes, choisir un fournisseur, un lot et le statut Partielle. Vérifier la liste, replier le panneau et vérifier que le compteur affiche 3. Effacer les critères et vérifier le retour à la liste complète. Refaire sur tablette.
