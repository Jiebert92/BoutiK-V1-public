# BoutiK : correction de salle 5
Version 0.3.5-SALLES-C5 · code 57 · schéma commerce 19
Date : 23 novembre 2026

## Statut et périmètre
La correction 5 est implémentée dans les sources cumulatives, avec les corrections 1 à 4 conservées. Elle distingue le déplacement d’une personne du transfert de ses consommations. Le dépôt transactionnel, les règles de sélection, la persistance, le comptage des personnes, le journal et le dialogue de service sont raccordés.

Cette livraison est destinée à la compilation et à la recette Android. Aucun APK, aucune compilation Android réussie, aucun test SQLCipher sur appareil et aucune validation visuelle ou tactile ne sont revendiqués. L’application entière n’est pas déclarée achevée. Les écarts de salle 6 à 8 restent ouverts.

## Parcours livré
1. Ouvrir le plan de salle en mode Service et sélectionner une place.
2. Choisir « Déplacer la personne / les consommations ».
3. Choisir explicitement l’un des trois modes ci-dessous.
4. Sélectionner la table et la place d’arrivée. Une autre place de la même table est également possible.
5. Saisir un motif. Pour des lignes seules vers une place déjà en cours, cocher la confirmation d’ajout.
6. Toucher « Vérifier ». Le récapitulatif présente l’origine, la destination, le déplacement ou non de la personne, les lignes transférées, leur valeur, les lignes laissées et le motif.
7. Confirmer le déplacement. Une annulation ou un retour au formulaire ne déclenche aucune écriture.

### Personne seule
Une personne change de place. Aucune ligne de commande ne change de séance ou de place. Les consommations impayées restent visibles à l’origine et doivent y être réglées ou transférées ensuite.

Une place d’origine avec des consommations restantes n’est pas présentée comme libre. Elle conserve son état de service et affiche une explication indiquant qu’aucune personne n’y est installée. Elle ne compte plus dans le nombre de personnes. Cette réservation financière évite de mélanger les consommations d’un ancien occupant avec celles d’un nouvel arrivant.

### Personne et toutes ses consommations
La personne et toutes les lignes non réglées de sa place sont transférées ensemble. Les lignes payées et annulées restent dans l’historique d’origine. La liste des lignes est figée : une commande ajoutée après ouverture du dialogue n’est pas embarquée silencieusement.

L’instant d’installation est conservé. Les instants de prise de commande et de service sont conservés lorsque le dossier de service correspondant accompagne la personne. Les états des lignes ne sont pas modifiés.

### Lignes sélectionnées uniquement
Seules les lignes cochées changent de place. La personne reste à l’origine. Aucun occupant n’est créé à destination par le seul transfert de consommations.

Chaque ligne est transférée en entier. Le fractionnement d’une quantité à l’intérieur d’une ligne n’est pas ajouté dans cette correction. Les quantités, prix, états de préparation, coûts et consommations de stock restent inchangés.

Une place déjà occupée ou portant des lignes peut recevoir les lignes sélectionnées uniquement après confirmation explicite. Son occupant ne change pas. Une place vide recevant des lignes devient un dossier financier sans personne installée.

## Protections du dépôt
- Permission « sale.validate », magasin courant, séance source ouverte et tables du magasin.
- Contrôle des révisions des tables, séances et places.
- Contrôle de la liste complète des lignes actives et de leurs révisions à l’origine et à destination.
- Contrôle des groupes d’addition au moment de la confirmation, y compris si leur appartenance a changé depuis le récapitulatif.
- Refus d’une personne vers une place occupée ou portant déjà des consommations.
- Refus d’un déplacement vers la place d’origine elle-même.
- Refus des identifiants de lignes dupliqués, étrangers, payés ou annulés.
- Refus d’un mode incohérent avec la sélection ou d’un déplacement de personne depuis une place sans occupant.
- Limite de 100 lignes actives à l’origine pour ce parcours ; motif non vide, limité à 500 caractères.
- Transaction unique et identifiant d’opération réutilisable pour l’idempotence.
- Aucun appel de vente, paiement, annulation ou consommation de stock dans le déplacement.

### Additions de groupe
Un déplacement à l’intérieur de la même addition de groupe est permis. Un transfert entre des groupes différents, ou entre une place groupée et une place hors groupe, est refusé pour éviter un changement silencieux de payeur. Le message demande de dissoudre le groupe concerné avant ce transfert.

Cette règle est une protection d’implémentation explicite. Elle ne constitue pas l’ajout d’un mécanisme de changement de payeur avancé. Les groupes de tables entières et leurs commandes futures, livrés avec la correction 3, sont conservés.

### Ancien parcours textuel
L’ancienne commande MOVE ne peut plus servir à déplacer depuis ou vers une séance rattachée à une table. Elle reste réservée aux séances sans plan. L’écran historique oriente les séances de table vers la place du plan de salle. Cela empêche de contourner le nouveau choix explicite.

## Modèle de données et historique
Aucune migration supplémentaire n’est ajoutée : le schéma reste en version 19.

La propriété JSON « personPresent » sépare la présence physique de l’état financier de la place. Son absence sur les anciennes données conserve le comportement antérieur : une place non terminée est considérée comme occupée. La réinstallation sur une place terminée rétablit explicitement la présence.

Les lignes conservent leurs identifiants. Le transfert modifie uniquement leurs références de séance et de place, leur révision et leur historique JSON de déplacement. L’événement FLOOR_SERVICE_MOVED conserve les places et lignes avant opération, l’origine, la destination, le mode, les nombres de lignes transférées et restantes, le motif et les informations habituelles d’auteur, appareil, magasin et instant du journal.

Les séances sont resynchronisées à partir des personnes réellement présentes. Une séance sans personne mais avec des consommations reste ouverte. Une séance vide et sans addition commune active peut se clôturer selon les règles existantes.

## Contrôles exécutés
Les journaux bruts sont inclus dans delivery/correction5/validation.

- 49 tests ciblés de salle passent : 17 pour la correction 5 et 32 de non-régression des corrections 1 à 4.
- 45 tests de schéma sectoriel et d’intégration catalogue passent.
- Total : 94 tests distincts ciblés passent.
- Deux contrôles déjà compris dans ces 94 ont été relancés après le dernier renforcement du garde-fou de l’ancien parcours ; ils passent également. Ils ne sont pas ajoutés au total.
- La politique Java réellement utilisée en production est compilée avec javac et exécutée : 1 543 assertions de déplacement passent.
- Les politiques existantes passent aussi : 170 assertions de service et 359 assertions de géométrie.
- Les tests SQLite vérifient notamment le transfert de références sans changement des champs commerciaux, les prédicats de magasin/révision et le retour arrière transactionnel en cas d’échec.
- Les autres contrôles sont des vérifications statiques de raccordement et de protections. Ils ne sont pas présentés comme une exécution du dépôt Kotlin Android.
- Les six fichiers Kotlin nouveaux ou modifiés ne produisent aucun diagnostic du parseur utilisé. Quatre diagnostics préexistants subsistent dans AccessScreens.kt et TestDatabaseFiles.kt ; ces deux fichiers sont identiques à la base C34. Ce contrôle n’est pas une compilation Kotlin.

### Tests Android fournis, non exécutés
FloorServiceMoveRepositoryTest.kt contient 12 scénarios pour le dépôt Android/SQLCipher : les trois modes, conservation du nombre de personnes, transfert dans la même table, données devenues obsolètes, destination occupée, confirmation de fusion, doublons, idempotence, groupes et refus de l’ancien parcours.

Deux tests historiques ont été adaptés aux contrats désormais en vigueur : facture unique de groupe avec liste figée, et refus du MOVE historique pour une séance de table. Ils ne sont pas déclarés exécutés ici.

## Recette sur appareil
A. Installer A1, lui ajouter deux consommations, puis déplacer la personne seule vers B1. Attendu : une personne au total, les deux lignes restent sur A1, message financier visible sur A1.
B. Transférer ensuite une seule des lignes de A1 vers B1 en mode lignes sélectionnées. Attendu : confirmation d’ajout, une ligne de chaque côté, aucune personne supplémentaire.
C. Sur une nouvelle séance, déplacer A1 avec toutes ses consommations vers B2. Attendu : lignes et personne à B2, place source terminée si rien ne reste, stock inchangé.
D. Déplacer une personne de A1 vers A2 sur la même table. Attendu : une personne au total, aucune clôture intempestive de la séance.
E. Essayer de déplacer une personne vers une place occupée. Attendu : destination non sélectionnable ou refus du dépôt.
F. Ouvrir le déplacement puis ajouter, servir ou régler une ligne depuis un autre accès. Attendu : refus et demande de rouvrir le déplacement ; aucune écriture partielle.
G. Essayer de transférer vers une addition de groupe différente. Attendu : refus explicite ; aucun changement de payeur ni séance vide persistée à tort.
H. Déplacer à l’intérieur d’un groupe de tables entières. Attendu : groupe conservé, facture commune toujours cohérente.
I. Vérifier les lignes déjà payées et annulées : elles ne sont jamais proposées au transfert.
J. Annuler à chaque étape et vérifier l’absence de modification. Vérifier le journal après un déplacement confirmé.
K. Régler les consommations restées sur une place sans personne, puis réinstaller quelqu’un. Attendu : aucune dette masquée et présence correctement rétablie.
L. Vérifier téléphone étroit, tablette portrait/paysage, grandes polices, défilement, boutons et lisibilité du récapitulatif.

## Installation et livrables
Extraire le ZIP cumulatif et ouvrir Opaline_DEV/android-client. La version attendue est 0.3.5-SALLES-C5, code 57. Le ZIP n’est pas un simple correctif à copier dans un ancien dossier.

Le HTML de livraison est une enveloppe autonome contenant le même ZIP, le rapport et le document maître. Il ne constitue pas un aperçu de l’interface de l’application. La charte et les références HTML existantes ne sont pas remplacées.

Avant une installation de recette, conserver une sauvegarde des données. Ne pas utiliser cette livraison comme une validation de mise en production.

## Suite conservée
La correction 5 est livrée au niveau des sources, sous réserve de compilation et de recette Android. Les corrections de salle 6 à 8 et les autres écarts du dossier restent à traiter. Les stations de préparation configurables ne sont pas ajoutées ici. Aucun pourcentage global de conformité n’est attribué.
