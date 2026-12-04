# BoutiK 0.8.7 | Retour à la liste des commandes

Point de contrôle cumulatif : base 0.8.6, code Android 97. Livraison des sources pour recette.

## Correction livrée
Dans Approvisionnement → Commandes, la recherche libre, les cinq filtres et l’état ouvert ou replié du panneau restent en mémoire quand on ouvre une fiche et qu’on revient à la liste sans quitter le parcours Commandes. Le bouton d’effacement conserve son rôle. Aucun changement de périmètre : les quantités, la réception, les écritures de stock et le schéma SQLite ne sont pas modifiés. La position de défilement et la page ne font pas partie de cette correction.

## Contrôles
Deux vérifications statiques de la conservation des filtres et de leur effacement, douze assertions JVM des filtres date et ligne et douze tests de régression du journal ont réussi. L’intégrité du ZIP et l’identité de sa copie intégrée au HTML ont été vérifiées. Compilation bloquée avant compilation Kotlin : téléchargement de Gradle impossible (`UnknownHostException`). Aucun APK livré ni essai sur appareil. La refonte globale n’est pas déclarée terminée.

## Vérification sur Android
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Dans Commandes, saisir une recherche, sélectionner un fournisseur et un lot, replier le panneau, puis ouvrir une commande de la liste. Revenir avec le bouton prévu dans la fiche. Vérifier la recherche, les critères, le compteur et le panneau toujours replié. Effacer ensuite les critères et vérifier le retour à la liste complète.
