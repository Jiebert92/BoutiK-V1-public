# BoutiK : livraison des corrections de salle 3 et 4
Version 0.3.4-SALLES-C34 · code 56 · schéma commerce 19

## Statut de la livraison
Sources cumulatives livrées pour les corrections 3 et 4, avec les corrections 1 et 2 conservées. Les commandes de dépôt, leur persistance, le modèle de lecture et les écrans sont raccordés. Ce livrable est destiné à la compilation et à la recette Android par Herbert. Aucun APK, aucune compilation Android réussie et aucune validation tactile ou visuelle sur appareil ne sont revendiqués.
L’application entière n’est pas déclarée achevée. Les écarts 5 à 8 de salle et les autres chantiers du rapport précédent restent ouverts.

## Correction 3 : tables entières et addition commune
### Parcours livré
1. Passer en mode Service et choisir « Réunir des tables ».
2. Nommer l’addition commune, puis toucher de deux à douze tables sur le plan. Les tables sélectionnées sont mises en évidence ; leur liste est affichée avant validation.
3. Valider « Réunir les tables ». Une séance de salle vide est créée si une table n’en possède pas déjà une. Les séances existantes sont conservées.
4. Les tables du groupe sont reliées sur le plan et partagent une couleur de contour. Le groupe reste accessible depuis la liste des groupes.
5. Les commandes existantes et futures des séances concernées, y compris les commandes de table sans place individuelle, sont incluses dans l’addition commune.
6. « Facturer le groupe » règle les lignes servies avec une seule vente et une seule facture. Les moyens de paiement peuvent être combinés ; leur somme doit correspondre au montant à régler.

### Règles et traçabilité
- Le regroupement relie des tables entières, sans recopier une liste figée de chaises. Une nouvelle place installée ensuite appartient donc à la même addition.
- Les commandes non servies ne sont pas facturées. Le groupe reste ouvert si des commandes sont encore en attente ou si des personnes sont encore installées.
- La sélection des lignes servies est figée dans le formulaire. Si les lignes à régler changent avant validation, l’opération est refusée et le total doit être revu.
- Une facture commune conserve un instantané des commandes, séances et places d’origine. La même vente est liée à chaque séance avec son allocation de lignes, sans créer une vente supplémentaire par table.
- Une table ne peut pas appartenir à deux groupes de tables actifs. Un groupe de places existant sur une séance doit être dissous avant de réunir la table entière.
- Le règlement individuel d’une table regroupée est bloqué : passer par l’addition commune ou dissoudre explicitement le groupe.
- Les déplacements de personnes vers ou depuis un groupe de tables exigent sa dissolution préalable dans cette version, afin de ne pas déplacer implicitement une dette entre payeurs.
- Dissoudre le groupe conserve les séances, commandes et factures ; seules les liaisons actives sont retirées après archivage de leur état.
- Le regroupement est un lien graphique et de service. Il ne fusionne pas physiquement les meubles et ne les déplace pas automatiquement en bloc.

## Correction 4 : places temporaires par séance
### Parcours livré
1. En mode Service, sélectionner une table puis « Places pour cette séance ». Le panneau de table donne aussi accès à l’ajustement des places.
2. Le dialogue distingue la capacité du plan permanent et celle de la séance.
3. Utiliser −1 / +1, dans la limite de 0 à 24 places, puis confirmer l’application à la séance.
4. Le bouton de retour à la capacité du plan prépare la valeur permanente ; la validation reste explicite.
5. Un prêt temporaire peut retirer la dernière place libre de la source et ajouter une place à une autre table de la même zone. Les deux écritures sont exécutées dans une seule transaction.
6. À la clôture de la séance, son ajustement cesse d’être affiché et le plan permanent est utilisé pour la séance suivante. L’historique de l’ajustement reste conservé.

### Protections
- Le document permanent de la table n’est pas modifié par ces commandes de service.
- Une réduction ne renumérote pas les personnes. Les dernières places supprimées doivent être libres, sans commande non réglée et sans liaison active à un groupe de places.
- L’installation d’une personne, la reconnaissance d’une place et le déplacement vers une table utilisent la capacité effective de la séance.
- Le prêt temporaire déplace une capacité libre, pas une personne ni ses consommations. Le transfert physique permanent de chaise de la correction 2 reste réservé au mode Organiser et aux tables sans séance active.
- Les révisions des tables et séances sont contrôlées avant écriture. Une modification concurrente entraîne un refus, pas un écrasement silencieux.
- Une séance avec des personnes installées, un groupe de tables ou des commandes non réglées ne peut pas être clôturée directement.
- Le prêt conserve le total des places au moment de la transaction. Les ajustements restent ensuite propres à chaque séance ; il ne s’agit pas d’un inventaire global de mobilier ni d’un registre de prêts avec retour physique couplé.

## Persistance et migration 18 vers 19
Nouvelles tables : floor_group_tables pour les liens de tables entières ; floor_session_layout pour les capacités temporaires.
La migration reconstruit deux tables existantes en recopiant leurs lignes : sector_sessions accepte une séance de salle vide avec zéro personne ; sector_session_sales autorise une facture commune liée à plusieurs séances tout en interdisant le doublon d’une même paire séance/vente.
Les déclencheurs de révision, de portée et d’immutabilité sont rétablis. La migration est transactionnelle, vérifie les clés étrangères avant validation et n’utilise aucun effacement de base comme solution de repli.
Des essais SQLite avec séances, places, groupes et liens de facturation existants ont réussi. Cette vérification sur SQLite de bureau ne remplace pas l’essai de migration SQLCipher sur appareil Android. Sauvegarder impérativement avant installation de recette.

## Vérifications réellement exécutées
- 77 tests ciblés ont un résultat réussi : 22 propres aux corrections 3 et 4, 10 des corrections 1 et 2, plus les contrôles sectoriels et d’intégration catalogue.
- L’exécution groupée a été interrompue par la limite de temps de l’environnement après 74 résultats réussis. Les trois tests restants ont été exécutés séparément et réussissent. Les deux journaux et la synthèse sont inclus. Ce n’est pas une exécution ininterrompue de la suite entière.
- FloorServicePolicy.java, utilisé par les commandes de production, a été compilé et exécuté sur JVM : 170 assertions réussies sur les capacités, protections de places, groupes de tables et sélections de facturation.
- FloorLayoutPolicy.java de la livraison précédente a été recompilé et exécuté : 359 assertions géométriques réussies.
- Les requêtes SQL littérales du dépôt ont été préparées sur le schéma 19. Les tests vérifient notamment la migration avec données, l’immutabilité des liens de facture, la portée boutique, les révisions, le rollback des deux ajustements et l’absence de reprise d’une ancienne capacité sur une nouvelle séance.
- Les tests de raccordement de sources contrôlent les appels UI/dépôt, la facture unique, l’instantané d’allocation et l’absence de modification du plan permanent dans les commandes temporaires. Ils ne constituent pas une exécution instrumentée de Compose ou de LocalCommerce sur Android.
- Analyse Tree-sitter : quatre diagnostics dans les deux fichiers déjà signalés de la base fournie, AccessScreens.kt et TestDatabaseFiles.kt ; aucun nouveau fichier signalé. Cette analyse ne remplace pas le compilateur Kotlin.
- Une référence à la table sélectionnée utilisée avant sa déclaration dans l’écran de salle a été replacée avant ses usages pendant cette intégration.

## Fichiers principaux
- LocalCommerce.kt : migration, groupes de tables, capacités de séance, règlement commun et instantané de facture.
- FloorPlanScreens.kt : sélection graphique, liaisons de groupe, projection des places temporaires et navigation.
- SectorScreens.kt : appels des nouvelles commandes, formulaire de paiement commun et messages d’erreur.
- FloorTemporaryCapacityDialog.kt : ajustement, prêt de place et confirmations.
- FloorTableSelection.kt : sélection figée des identifiants et révisions.
- FloorServicePolicy.java : règles de domaine testables sans Android.
- floor_service_schema.sql : migration 19 et nouvelles contraintes.
- tools/test_floor_corrections34.py et tests-jvm/FloorServicePolicyChecks.java : tests reproductibles.
Un diff des changements et un manifeste SHA-256 sont inclus dans l’archive.

## Compilation et installation de recette
1. Sauvegarder les données et conserver la livraison précédente.
2. Décompresser ce ZIP cumulatif dans un nouveau dossier, sans superposer plusieurs versions.
3. Ouvrir Opaline_DEV/android-client.
4. Le wrapper Gradle 9.1.0 est conservé. La version applicative est 56 et le schéma est 19.
5. Windows : gradlew.bat :app:assembleDebug
6. Linux/macOS : sh gradlew :app:assembleDebug
Ne pas rétrograder directement une base migrée en 19 vers l’ancienne application. Utiliser une sauvegarde de recette si un retour arrière est nécessaire.

## Recette prioritaire après compilation
A. Migration : installer sur une copie de données contenant une séance ouverte, des commandes et une facture existante. Vérifier leur présence après migration.
B. Réunir A et B avant toute installation de personne. Installer ensuite A1 et B1 : vérifier le groupe, les couleurs et les liaisons graphiques.
C. Ajouter une commande à A1 et une commande de table sans place sur B. Les servir et facturer le groupe : vérifier une seule vente, une seule facture et les allocations vers les deux séances.
D. Conserver une commande en préparation pendant un premier règlement : vérifier qu’elle reste non réglée et que le groupe reste ouvert.
E. Ajouter une ligne servie après ouverture du formulaire de paiement : vérifier le refus de validation et la demande de revoir le total.
F. Dissoudre un groupe non réglé : vérifier que les commandes et personnes restent sur leurs séances d’origine.
G. Table permanente de quatre places : passer la séance à six, installer une personne à la place 6, puis tenter de revenir à quatre : le refus est attendu.
H. Libérer ou déplacer la personne, puis réduire les places : vérifier l’absence de renumérotation des autres places.
I. Prêter une place libre de A à B : vérifier A −1 et B +1, puis vérifier que le mode Organiser affiche toujours le plan permanent.
J. Clôturer les séances vides et ouvrir une nouvelle séance : vérifier le retour à la capacité permanente.
K. Vérifier téléphone étroit, tablette portrait/paysage, grandes polices, sélection des tables, dialogue de capacité et gestes des corrections 1 et 2.

## Limites et suite
La compilation Android, le rendu des liaisons, le cadrage des dialogues et la recette de paiement de bout en bout restent à réaliser sur appareil. Aucun pourcentage global de conformité n’est attribué.
Le prochain écart de salle est le numéro 5 : choix complet de déplacement personne seule / personne avec consommations / sélection de lignes. Les stations de préparation configurables et les autres écarts 6 à 8 ne sont pas ajoutés dans cette livraison.
