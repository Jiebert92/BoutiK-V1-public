# BoutiK : correction de salle 6
Version 0.3.6-SALLES-C6 · code 58 · schéma commerce 20
Date : 23 novembre 2026

## Statut et périmètre exact
Cette archive cumulative reprend la livraison C5 fournie par Herbert. Les corrections de salle 1 à 5 sont conservées. La correction 6 ajoute les règles de préparation par produit, les stations configurables, le routage automatique des nouvelles commandes et leurs files de suivi.
Les écrans, commandes de dépôt, autorisations, persistance, migration et journalisation sont raccordés dans les sources. Ce livrable est destiné à la compilation et à la recette Android par Herbert. Aucun APK, aucune compilation Android réussie, aucun test SQLCipher sur appareil et aucune validation tactile ou visuelle ne sont revendiqués.
L’application globale n’est pas déclarée achevée. Les écarts de salle 7 et 8 et les autres réserves du dossier restent ouverts.

## Correction 6 : fonctionnement livré
### Stations configurables
Dans Bar & Restaurant → Réglages, la section « Préparation et stations » permet à un profil autorisé à modifier le catalogue :
- d’installer les stations proposées manquantes : Comptoir / service direct, Cuisine, Bar / cocktails, Grill et Pâtisserie ;
- de créer une station personnalisée, la renommer et l’activer ou la désactiver ;
- de définir si la station réalise une préparation ou assure seulement un service direct ;
- de configurer le service de chaque produit/variante.
La limite est de 32 stations par établissement. Les noms doivent être distincts dans l’établissement. L’installation des propositions est répétable et ne réinitialise pas les stations existantes.
Une station affectée à un produit ne peut pas être désactivée ni changer de type avant réaffectation. Les commandes non terminées portant son instantané empêchent également ce changement. Le renommage reste possible, sans réécriture des anciennes commandes.

### Règle du produit
Pour chaque produit/variante, choisir « Nécessite une préparation » puis une station compatible. La règle est enregistrée par établissement et identifiant produit ; elle s’applique aux approvisionnements présents et futurs de ce produit, pas automatiquement aux autres variantes.
Exemples : une bouteille prête à remettre peut aller au Comptoir / service direct ; un cocktail peut nécessiter une préparation au Bar / cocktails ; une grillade peut aller au Grill.
Aucun classement n’est déduit du nom du produit ni du type de commerce. Un bar peut donc préparer un cocktail sans être forcé dans un circuit direct.
Les stations sont proposées, mais les règles des produits ne sont pas remplies arbitrairement à la migration. Un produit non configuré bloque la prise d’une nouvelle commande avec une explication et un accès à sa configuration pour les profils autorisés. Le propriétaire doit effectuer cette configuration initiale.

### Prise de commande automatique
Les deux entrées de prise de commande du service utilisent le même dialogue : depuis une place du plan et depuis le détail d’une séance.
Le vendeur choisit l’article/approvisionnement et la quantité. La destination est affichée automatiquement ; le choix manuel « Bar/Cuisine » n’est plus demandé à chaque commande.
Le dialogue permet d’initialiser les stations si elles manquent, de configurer le produit sur place et d’actualiser les règles et disponibilités. Le serveur ne peut pas contourner la règle du produit avec un circuit manuel incompatible.
Le dépôt résout lui-même la destination et vérifie les révisions transmises. Une règle ou une station devenue obsolète entraîne un refus avant la réservation de stock. La règle et le nom de station appliqués sont conservés dans les données de la commande.

### Files et états
L’onglet « Préparation » remplace le libellé générique « Cuisine ». Il permet de filtrer : toutes les préparations, service direct, toutes les commandes en cours, ou une station précise.
Les cartes affichent l’article, la quantité, la table/place, la station et l’état. Elles utilisent une colonne sur smartphone et deux colonnes à partir de 900 dp sur tablette large.
Un produit avec préparation suit : Commandé → En préparation → Prêt → Servi.
Un produit direct suit : Commandé → Servi, sans étape artificielle de préparation. L’enregistrement de la commande ne prétend pas que la remise physique a déjà eu lieu.
La production de portions et les recettes restent accessibles sous une section distincte : créer du stock préparé n’est pas confondu avec préparer une commande de service.

### Protection du bouton « Servir la place »
Le raccourci historique pouvait faire passer automatiquement une ligne de cuisine par plusieurs états. Il ne le fait plus.
Toutes les lignes de préparation concernées doivent déjà être Prêtes ; les lignes directes doivent être Commandées. Sinon, l’opération entière est refusée et aucune ligne n’est partiellement servie. Le message renvoie à la file de préparation.

## Historique et compatibilité
Les commandes existantes ne sont pas reclassées à partir des nouvelles règles. Elles conservent leur circuit historique et sont présentées comme « Cuisine · historique » ou « Service direct · historique » lorsqu’elles n’ont pas encore d’instantané de préparation.
Les nouvelles commandes conservent l’identifiant et le nom de la station, son type, sa révision et la révision de la règle produit. Renommer une station ou changer une règle ne modifie pas les commandes déjà prises.
Pour rester compatible avec les moteurs historiques, le champ technique route conserve les valeurs BAR et KITCHEN : elles représentent respectivement le circuit direct et le circuit avec préparation. La station métier réelle est portée par l’instantané JSON et affichée dans les nouveaux écrans. Les exports historiques bruts qui lisent seulement route ne sont pas refondus dans cette livraison.
Les transferts de consommations de la correction 5 conservent ces données de commande ; ils ne changent pas leur destination de préparation.

## Persistance et sécurité
Migration additive 19 → 20 : ajout de preparation_stations et product_preparation_rules, de leurs index et déclencheurs. Aucune suppression ni réécriture des commandes historiques n’est effectuée.
Les contraintes vérifient le magasin, l’existence du produit, l’activité et la compatibilité de la station, les révisions et les stations encore affectées. Les mutations passent par la permission catalog.write, le mécanisme transactionnel/idempotent existant et le journal permanent.
Les profils sans cette permission peuvent consulter et prendre les commandes selon leurs droits, mais pas configurer les règles. Les transitions de service conservent les permissions existantes.

## Contrôles réellement exécutés
Les journaux et la synthèse sont inclus dans delivery/correction6/validation.
- 29 tests spécifiques C6 réussissent : règles de préparation, contraintes SQL, portée établissement, révisions, désactivation, migration avec commande historique, raccordements et protections du raccourci de service.
- 94 tests ciblés de non-régression des corrections 1 à 5, du schéma sectoriel et de l’intégration catalogue ont un résultat réussi.
- Total : 123 tests ciblés distincts réussis. Les premières exécutions de non-régression ont été limitées dans le temps ; seuls les tests restants ont été repris dans trois lots. Il ne s’agit pas d’une exécution globale ininterrompue.
- PreparationPolicy.java, utilisé en production, a été compilé avec javac puis exécuté sur JVM : 96 assertions réussies.
- Les tests SQL et de raccordement ne sont pas une exécution du dépôt Kotlin/SQLCipher sur Android.
- Un contrôle lexical des délimiteurs des six fichiers Kotlin nouveaux ou modifiés réussit. Il ne vérifie ni les types ni la résolution des références. Le parseur Kotlin supplémentaire n’a pas pu être installé ; aucune validation grammaticale Kotlin n’est revendiquée pour C6.
- Quinze scénarios Android/SQLCipher sont fournis dans PreparationRepositoryTest.kt, mais n’ont pas été exécutés. Les fixtures historiques de commande ont été adaptées pour configurer explicitement leurs produits ; le test historique qui attendait le saut des étapes de cuisine a été remplacé par le contrôle du refus avant l’état Prêt.

## Fichiers principaux
- LocalCommerce.kt : migration 20, commandes de configuration, routage autoritaire et protection du service.
- PreparationPolicy.java : règles de compatibilité et progression testées sur JVM.
- PreparationScreens.kt : réglages, station, produit, commande automatique et files.
- SectorScreens.kt : raccordement des parcours et messages.
- preparation_schema.sql : nouvelles tables et contraintes.
- tools/test_preparation_c6.py et tests-jvm/PreparationPolicyChecks.java : tests exécutables.
- androidTest/.../PreparationRepositoryTest.kt : scénarios appareil fournis.

## Recette prioritaire après compilation
1. Sauvegarder puis tester la migration sur une copie de données C5 : vérifier séances, commandes et factures existantes.
2. Ouvrir Bar & Restaurant → Réglages → Préparation et stations. Installer les propositions.
3. Configurer une bouteille en service direct et un plat en préparation Cuisine. Prendre une commande depuis une place, puis depuis une séance : la destination doit s’afficher sans sélecteur manuel de circuit.
4. Vérifier que la bouteille passe de Commandé à Servi sans préparation et que le plat suit En préparation puis Prêt avant Servi.
5. En mode Bar, configurer un cocktail sur Bar / cocktails : la préparation doit rester possible.
6. Tenter « Servir la place » avec un plat encore Commandé ou En préparation : refus attendu, sans changement partiel des autres lignes.
7. Créer une station personnalisée, renommer une station, changer la règle d’un produit et vérifier que les anciennes commandes gardent leur instantané.
8. Essayer de désactiver une station affectée ou portant une commande en cours : refus attendu. Réaffecter et terminer avant de réessayer.
9. Ouvrir une commande, changer sa règle depuis un autre accès, puis valider : refus pour données obsolètes et possibilité d’actualiser.
10. Vérifier les filtres par station, les lignes directes, les commandes historiques et le panneau de production distinct.
11. Vérifier les permissions, le retour arrière, le clavier, les grandes polices, le smartphone étroit et la tablette portrait/paysage.
12. Rejouer les déplacements C5 et la facture commune C3 pour confirmer que le routage et les instantanés sont conservés.

## Compilation et précautions
Extraire le ZIP cumulatif dans un nouveau dossier et ouvrir Opaline_DEV/android-client. Version attendue : 0.3.6-SALLES-C6, code 58, schéma 20. Wrapper Gradle 9.1.0 conservé.
Windows : gradlew.bat :app:assembleDebug
Linux/macOS : sh gradlew :app:assembleDebug
Conserver une sauvegarde avant migration et ne pas rétrograder directement une base 20 vers une application utilisant le schéma 19. Aucun contournement par effacement de base n’est prévu.
Le HTML de livraison est une enveloppe contenant exactement le ZIP, le rapport et le document maître. Il ne remplace pas la charte de l’application et n’est pas une maquette.

## Limites et suite
La configuration produit se fait individuellement ; aucun import massif des règles ni héritage automatique entre variantes n’est ajouté. Les files sont locales à l’application ; cette correction n’ajoute ni imprimante cuisine, ni écran distant synchronisé, ni notifications push. La cohérence native, les gestes et SQLCipher doivent encore être vérifiés après compilation.
La correction 6 est livrée dans les sources, sous réserve de cette recette. Les écarts 7 et 8 du rapport de salle restent ouverts, sans élargissement de périmètre ni affirmation de conformité globale.
