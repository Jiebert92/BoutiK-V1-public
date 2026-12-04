# BoutiK 0.9.1-T12 : tablette, blocs 1 et 2

## Décision
Une seule navigation et une seule logique métier, avec une disposition calculée selon l’espace disponible. Deux applications distinctes auraient doublé les raccordements et une bascule fondée seulement sur orientation aurait comprimé les fenêtres partagées. Le rail reste à gauche, compact ou élargi avec libellés, et le volet compact revient si largeur/hauteur ou échelle de texte le demandent.

## Livré
- Bloc 1 : calcul du rail par `ViewportPolicy`; le contenu reçoit ses propres dimensions après le rail, la barre et les marges système. La hauteur de travail tient compte du clavier. Les écrans consommateurs réutilisent ces dimensions, les assistants mesurent leur fenêtre, et les destinations et droits existants sont conservés. Les changements liés aux dimensions sont gérés sans recréer l’activité principale; cela ne promet pas la restauration après fermeture forcée ni après arrêt du processus.
- Bloc 2 : priorité puis indicateurs sur l’accueil tablette intermédiaire; sur fenêtre large, indicateurs et factures à gauche, priorités à droite. Les raccourcis restent au nombre de quatre pour un profil autorisé. Les raccourcis et les cartes d’indicateurs de l’accueil et du tableau de bord global égalisent la hauteur au sein d’une rangée en fonction du texte, sans hauteur maximale. Le nombre de colonnes tient compte de la largeur et de la taille de police.
- Pas de changement de schéma, de permissions ni de calcul de vente/stock. Apparence Lagon par défaut et proposition biométrique précédentes conservées. Blocs 3 à 6 hors périmètre.

## Vérification
53 tests ciblés réussis, dont le calcul JVM du rail et des colonnes à plusieurs dimensions, analyse syntaxique de toutes les sources Kotlin, intégrité métier et contrat de navigation. Suite élargie : Suite élargie lancée, bilan final non inclus.

Compilation Android tentée; `services.gradle.org` non résolu avant compilation. Aucun APK produit. Le rendu, la continuité de saisie avec clavier et la rotation restent à valider sur émulateur ou appareil.
