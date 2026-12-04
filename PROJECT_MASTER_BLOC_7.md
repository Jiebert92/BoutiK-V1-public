# Point de contrôle actif · Bloc 7

Version cumulative 0.0.24-BLOC07, versionCode 24, base v8. Lire RAPPORT_BLOC_7.md et RECETTE_BLOC_7.md avant toute reprise. Livraison des sources sans APK ni validation native.

417 contrôles distincts réussis sur les exécutions documentées ; 50 fichiers Kotlin analysés grammaticalement ; 16 scénarios Android ajoutés mais non exécutés. Ne pas confondre ces contrôles avec une compilation.

Les cinq métiers sont raccordés aux parcours existants. Invariants : service et paiement distincts ; pas de double consommation ; unité physique entière ; identité et garantie figées ; batch fabricant distinct du lot ; contrôle physique sans perte automatique ; calibration explicitement validée ; photos locales chiffrées ; charte verrouillée conservée.

Réserves et limites détaillées au rapport. Prochain périmètre fonctionnel : Bloc 8. Les états ci-dessous sont historiques lorsqu’ils divergent de cet en-tête.

---

# Point de contrôle actif · Bloc 6

Version cumulative **0.0.23-BLOC06**, base commerciale **v7**. Lire RAPPORT_BLOC_6.md et RECETTE_BLOC_6.md.

Ventes, avances, négociation, retours/avoirs/remboursements, réservations, exceptions de crédit, comptes fournisseurs et réconciliation raccordés en sources. 340 contrôles distincts réussis sur exécutions combinées ; détail et échec initial conservés au rapport. 47 fichiers Kotlin analysés grammaticalement. Aucun APK ni validation Android annoncé.

Invariants : facture d’origine immuable ; avoir distinct du remboursement ; retour physique distinct du crédit ; avance encaissée une seule fois ; acompte réservé indisponible pour une autre opération ; prix négocié sans changement catalogue ; autorisations vérifiées au dépôt ; expiration sans perte automatique.

Les corrections de partage conservent le nom et les quantités d’origine. invoiceStatus affiche une dette non négative ; le remboursable reste distinct.

Prochain bloc fonctionnel : **Bloc 7, particularités des cinq métiers**. Ne pas rouvrir les décisions verrouillées. Les états ci-dessous sont historiques quand ils divergent de cet en-tête.

---

# Point de contrôle actif · Bloc 5

## État de reprise prioritaire
- Livraison source active : **0.0.22-BLOC05** ; base commerciale **v6**.
- Bloc 4 conservé. Bloc 5 : stock, risques, initialisation, transferts et inventaires raccordés en sources.
- 282 tests d’outillage distincts réussis ; 47 nouveaux tests, dont un test JVM à 30 scénarios ; 13 nouveaux scénarios Android fournis, non exécutés.
- Aucune compilation Android, aucun APK ni recette téléphone/tablette validés ici. L’absence de wrapper exécutable et d’environnement Android est documentée. Ne pas transformer ce statut en « terminé en production ».
- Charte Opaline verrouillée conservée ; composants et dialogues protégés inchangés. Toute nouvelle fenêtre reste dans cette charte.
- Règle de perte : constat → isolement à statuer → décision autorisée ; pas de perte automatique sur simple constat ou péremption.
- Transfert : demande/réservation → acceptation → expédition/transit → réception contrôlée partielle ou totale. Sous-lots et coûts connus d’origine conservés ; prix de vente destination inchangé.
- Portée actuelle des transferts : magasins de la même société dans la même base locale chiffrée. Aucune synchronisation multi-appareils prétendue.
- Inventaire : disponible, quarantaine et à-statuer séparés. Réservations/transit suivis par les dossiers de transfert. Les manquants ouvrent un risque, les écarts à-statuer imposent traitement et recomptage.
- Expiration : blocage de vente conservé ; isolement initial automatique si date dépassée ; isolement ultérieur explicite dans Stock, sans tâche planifiée Android à ce stade.
- Deux commandes antérieures modifiées de façon voulue : countStock et finishInventory. Revue et empreintes dans evidence/BLOC05 ; anciennes références préservées.
- Prochain bloc fonctionnel prévu : **Bloc 6, ventes et clients complets**. La validation native du Bloc 5 reste ouverte et doit être suivie, sans refaire les décisions verrouillées.

Lire RAPPORT_BLOC_5.md et RECETTE_BLOC_5.md avant toute reprise. Les anciens statuts ci-dessous sont historiques ; cet en-tête prévaut.

---

# Opaline · Point de contrôle maître cumulatif · Bloc 4

## État actif

Version source 0.0.21-BLOC04 ; base commerciale version 5. Intégration source du périmètre analytique du Bloc 4 remise dans le projet cumulatif. Lire RAPPORT_BLOC_4.md pour le périmètre exact. La qualification Android et l’acceptation utilisateur restent ouvertes : aucun APK, compilation Android ou test instrumenté exécuté n’est annoncé.

235 tests d’outillage distincts réussis : suite complète 234, puis 16 contrôles ciblés dont un nouveau. Le test moteur contient 52 scénarios JVM, dont un scénario sur 2 000 répartitions ; ne pas les additionner de nouveau au total. 25 nouveaux tests Android fournis, non exécutés ; 153 au total.

## Décisions et invariants du Bloc 4

1. CD1 = achat net connu + frais directs attribués. Inconnu n’est pas zéro. Une quantité commandée produit un coût prévisionnel ; une quantité retenue et un achat net corrigés exigent un motif.
2. Les allocations utilisent des fractions exactes et réconcilient les francs au plus fort reste, avec départage stable par identifiant. Les unités doivent être comparables.
3. Une référence de dépense est unique par magasin, sans double classification direct/exploitation. La référence ne dispense pas de contrôler les doublons réels sous des références différentes.
4. Budget et réel sont distincts. K est calculé, jamais saisi. Sa base CD1 est explicitement déclarée et justifiée sur le même magasin et horizon ; pas de grand livre automatique prétendu.
5. K budget annuel et K historique glissant ont des dates d’effet cohérentes. Horizon court averti, base nulle refusée, absence de charges distincte d’un zéro explicite. Pas de prorata temporel silencieux.
6. Une charge commune conserve son origine et ses parts. Seules les parts alimentent les CF locales. Chaque cible est autorisée dans la même société par une fonction limitée aux charges communes ; l’autorisation ordinaire ne change pas de portée.
7. La simulation K et son impact sur les coûts connus précèdent la publication. Les entrées modifiées imposent un nouveau calcul. Publier K ne change pas les prix.
8. CC2 reste obligatoirement nommé coût complet estimé. La majoration sur coût n’est pas un taux de marge sur chiffre d’affaires. Marge brute et contribution estimée sont séparées.
9. Prix conseillé, arrondi commercial et prix propriétaire sont distincts. L’application d’un prix est explicite, auditée et effective aujourd’hui ; aucune programmation future n’est prétendue.
10. Coûts rendus, références, décisions et valorisations sont versionnés. Une correction future ne réécrit pas les instantanés passés. Les charges analytiques ne créent aucun paiement ou mouvement de stock.
11. CMP/FIFO/spécifique sont raccordés comme valorisations analytiques des couches actuellement présentes, conservables sans consommation. Pas de coût automatique des marchandises vendues, de reconstruction de stock historique ou d’identification par numéro de série annoncé dans cette remise.
12. Une clôture analytique fige l’état capturé et son empreinte ; ce n’est pas une reconstruction automatique d’un bilan de stock historique.
13. Droits coûts dédiés, propriétaire autorisé par défaut ; gérant/vendeur/employé non autorisés par défaut. Profils personnalisés possibles. Formulaires et simulations purgés avec la session.
14. Charte verrouillée conservée par réutilisation des composants ; la conformité des nouveaux écrans reste à vérifier sur appareil. Rapports commerciaux antérieurs préservés.

## Reprise

Consulter ce point de contrôle avant toute modification. Ne pas annoncer les validations natives comme réussies. Les réserves détaillées, notamment valorisation historique, pièces jointes, gros volumes et fiscalité, restent celles du rapport. Ne pas rouvrir les décisions graphiques validées.

Les états antérieurs ci-dessous sont historiques et remplacés par cet état actif lorsqu’ils divergent. Les exigences non remplacées restent applicables.

---

## Continuité cumulée antérieure

# Opaline · Point de contrôle maître cumulatif · Bloc 3

## État actif au 21 novembre 2026

- Version des sources : 0.0.20-BLOC03 ; base commerciale : version 4.
- Bloc 3 raccordé dans le projet cumulatif : catalogue, catégories, variantes réelles, prix hérités/spécifiques, alias, conditionnements, conversions, fournisseurs, lots, achats directs/suivis et réceptions.
- 184 tests distincts exécutés avec succès sous Linux/JVM/SQLite/SQLCipher et contrôles de sources. 27 nouveaux tests Android fournis, non exécutés ; 128 tests instrumentés fournis au total.
- Aucune compilation Android, aucun APK et aucune recette visuelle native validés ici. Livraison des sources selon l’autorisation existante ; pas de téléchargement de Gradle/SDK/compilateur.
- Charte verrouillée conservée. Les composants visuels communs ne sont pas redessinés ; les nouveaux parcours réutilisent ces composants. La conformité sur appareil reste à vérifier.
- Aucun bloc partiel renommé en sous-livraison A/B/C. Le rapport expose les limites réelles et ne vaut pas acceptation utilisateur.

## Invariants de continuité à ne pas rouvrir

1. Le lot d’approvisionnement est logique, multiarticles et multifournisseurs. Une ligne d’achat reste rattachée à son fournisseur et à son document d’origine.
2. Produit, variante, format, conditionnement et lot ne sont pas confondus. Marque, modèle, segment et catégorie restent facultatifs quand ils ne sont pas pertinents.
3. Une variante inexistante n’est pas créée par génération de combinaisons. Sa création persistante est liée à son premier approvisionnement ; une variante épuisée reste présente.
4. Les saisies natives, les libellés et les équivalences utilisés sont conservés. Une correction future ne réécrit pas le passé.
5. Une estimation n’est pas une quantité de stock exacte. Une conversion doit être déterministe ou appuyée par un rendement observé avant validation.
6. Commandé, reçu, accepté, refusé et à décider sont distincts. Seul l’accepté devient vendable ; aucun stock négatif ni surréception silencieuse.
7. Chaque mutation significative est autorisée, transactionnelle, idempotente et auditée. Le magasin et la session sont contrôlés au dépôt, pas seulement à l’écran.
8. Les anciennes données ne sont ni effacées ni enrichies par des identités ou coûts inventés. Le rattachement fournisseur historique est explicite.
9. Les formulaires appartiennent à la session, survivent au changement de configuration via le ViewModel et sont purgés au verrouillage.
10. Les prix de vente et les montants d’achat sont séparés. Un coût inconnu n’est pas zéro. Le coût de revient complet est le prochain chantier, pas une fonction supposée acquise.

## Prochaine étape

Bloc 4 : coûts d’approvisionnement, répartition des frais et coût de revient. Réutiliser les lots, les fournisseurs, les instantanés de conditionnement et les quantités natives du Bloc 3. Consulter RAPPORT_BLOC_3.md et RECETTE_BLOC_3.md avant toute reprise. Les validations natives restent ouvertes.

## Règle de lecture du cumul

Le point de contrôle ci-dessus remplace les anciens états d’avancement. Les décisions fonctionnelles antérieures restent applicables sauf remplacement explicitement documenté. Les mentions « schéma catalogue préparé » ou « Bloc 3 à commencer » dans l’historique ci-dessous sont désormais caduques comme statuts, pas comme exigences. Les documents historiques sont conservés pour traçabilité, sans être présentés comme l’état actif.

---

## Continuité cumulée antérieure, conservée pour traçabilité

# Point de reprise courant : CP-BLOC02B

# CP-BLOC02B : transactions protégées et historique des accès

Version source : 0.0.18-CP-BLOC02B, versionCode 18. Reprise cumulative de CP-BLOC02A.
Cadre : baseline v6.2 et charte CP-OP11 conservées. Bloc 2 toujours en cours. Aucun APK produit ici.

## 1. Travail effectué
### Protection pendant les écritures commerciales
Le contrôle d’accès initial ne suffisait pas à définir l’ordre d’une révocation concurrente avec une transaction déjà en cours. SessionTransactionBoundary.java maintient désormais le même verrou que le dépôt d’accès pendant l’ensemble de la commande commerciale. Les opérations d’administration du même dépôt sont synchronisées sur ce verrou.
Le point d’entrée command() et l’enregistrement de brouillon passent par cette frontière. L’autorisation et les règles métier restent vérifiées à l’intérieur. En production, la construction du dépôt exige maintenant à la fois un contrôleur de session et une frontière transactionnelle ; l’exception de test reste limitée au mode débogage et à une base de nom distinct.
L’ordre de verrouillage est documenté : dépôt commercial, puis dépôt d’accès. Le dépôt d’accès ne doit jamais appeler le dépôt commercial sous son verrou. Cela évite d’introduire une inversion de verrouillage dans les chemins actuels.

Sémantique retenue : une transaction entrée avant la révocation peut se terminer ; la révocation attend sa sortie. Une transaction entrant après la révocation est refusée avant son écriture. Ce n’est ni une annulation rétroactive ni une transaction distribuée entre les deux bases. La garantie porte sur le processus local et l’instance de dépôt d’accès partagée par l’application ; elle n’est pas étendue à un autre processus ou à un autre appareil.

### Verrouillage de l’interface
Un jeton actif volatile est effacé immédiatement lors du verrouillage, sans attendre la file de travail du dépôt d’accès. Les nouvelles commandes et celles encore en attente sont refusées lorsqu’elles vérifient ce jeton. Les transactions déjà engagées conservent la sémantique ci-dessus. L’écran ne peut toujours pas être rouvert par un résultat tardif, grâce à la protection ajoutée en CP-BLOC02A.

### Journal de sécurité avant/après
Les changements de rattachement, de profil personnalisé, d’activation de compte et de paramètres d’établissement enregistrent désormais des états avant/après structurés, avec auteur, établissement, cible, date et motif.
Aucun mot de passe, sel, vérificateur ni jeton de session n’est ajouté aux instantanés. Les événements de changement de mot de passe ne conservent que l’action, pas le secret.
L’écran Historique reste compact : titre lisible, date et motif, puis détail dépliable. Les champs avant/après sont traduits en libellés compréhensibles plutôt qu’affichés uniquement en JSON. Les identifiants techniques restent consultables dans le détail pour la traçabilité.
Les événements anciens n’ont pas d’état avant/après reconstitué artificiellement : l’interface indique que le détail n’était pas enregistré.

## 2. Migration et conservation des données
La base d’accès passe de la version 1 à la version 2. La migration ajoute seulement deux colonnes before_state et after_state à security_events, avec valeur vide explicite pour les événements historiques. Aucun compte, vérificateur, rattachement, établissement ni événement existant n’est supprimé ou réécrit.
Le schéma commercial reste en version 3. Identifiant d’application, noms de bases et identifiants historiques sont conservés.
Le fichier access_migration_1_2.sql est exécuté par SQLiteOpenHelper lors d’une mise à jour. La migration est testée ici sur SQLite Python ; son test Android réel est fourni mais non exécuté.

## 3. Preuves exécutées
- 43 scénarios JVM réussis sur quatre classes Java de production compilées avec javac --release 17 : sessions, requêtes UI, dérivation de mot de passe et frontière transactionnelle. Il s’agit du code livré, pas d’une simulation Python.
- Les neuf nouveaux scénarios JVM vérifient notamment : validation avant travail, retour nul sans double exécution, propagation des erreurs, réentrance, libération du verrou après erreur, ordre transaction/révocation sur deux threads et refus d’une transaction après révocation.
- Vecteur PBKDF2 toujours comparé avec succès à Python hashlib.
- 82 tests sources/outillage/SQLite réussis : les 70 précédents, six tests de migration et six contrôles de raccordement transactionnel supplémentaires.
- Migration v1 vers v2 : conservation des lignes d’identité et des vérificateurs, conservation des événements, absence d’invention des états historiques, append avant/après, maintien des interdictions UPDATE/DELETE et égalité des colonnes entre base neuve et base migrée.
- 26 fichiers Kotlin analysés sans erreur de grammaire ; 21 XML analysés ; 66 requêtes commerciales littérales préparées dans SQLite. Ce n’est pas une compilation Kotlin/Compose.
- 15 tests Android de sécurité/migration fournis au total, dont trois nouveaux dans cette tranche : commande commerciale refusée après révocation, contenu avant/après d’un changement d’accès et migration réelle par SQLiteOpenHelper. Aucun de ces tests Android n’est présenté comme exécuté.
- Tentative de compilation native : arrêt avant compilation, GRADLE_9_1_0_NOT_AVAILABLE. Aucun APK, lint Android ou rendu natif de cette version.

Preuves : evidence/CP-BLOC02B/jvm-compile.log, jvm-tests.log, jvm-verification.json, source-sql-tests.log, static-validation.json, native-build.log et access_schema_v1.sql. Les données de test sont synthétiques.
Les contrôles d’intégrité historiques des commandes sont maintenus. L’enveloppe exacte du brouillon est normalisée pour comparer son corps métier inchangé ; des tests séparés imposent la présence de la frontière transactionnelle sur les deux chemins d’écriture.

## 4. Ce qui n’est pas terminé
Le bloc 2 n’est pas clôturé. Restent notamment : compilation et recette Android, exécution des tests instrumentés et des migrations sur appareil, découpage complet des états commerciaux de MainActivity, protection intégrale des bases, récupération du compte propriétaire, gestion complète de plusieurs entreprises, revue de sécurité et performances.
Le Keystore protège le vérificateur, pas l’ensemble de SQLite. La limitation persistante des essais utilise encore l’heure civile de l’appareil. La résistance à un appareil compromis n’est pas établie.
Le verrou partagé sérialise les transactions locales ; il ne rend pas les deux bases atomiques face à une panne ni ne constitue un protocole de synchronisation. Les opérations longues peuvent retarder une révocation : mesurer cette latence sur les appareils cibles. Les lectures ne sont pas toutes encapsulées dans une vue transactionnelle unique ; elles restent contrôlées par session et périmètre, avec recette native à effectuer.
La pagination est locale sur les données déjà chargées. Les limites de lecture préexistantes, les grands catalogues et la conservation des formulaires après erreur asynchrone restent à traiter.
Aucune nouvelle animation ni modification de charte dans cette tranche. Les corrections de relief, la compacité et les aides progressives précédentes sont conservées ; leur conformité native reste à vérifier.

## 5. Installation et point de reprise
Utiliser une copie de données de test. Installer en mise à jour avec la même signature, sans désinstaller ni effacer les données. Conserver les identifiants propriétaire déjà créés. Ne pas utiliser cette version pour des données irremplaçables ; la récupération du propriétaire et la sauvegarde chiffrée ne sont pas livrées.
Le point de reprise courant est CP-BLOC02B. Les rapports CP-BLOC02A et antérieurs sont historiques. L’autorisation d’enchaîner les blocs reste active, sans valoir validation d’un bloc incomplet. Le bloc 3 n’est pas engagé dans cette remise.


## Nouvelle regle de remise : blocs complets uniquement
Voir REGLE_LIVRAISON_BLOCS_COMPLETS.md. Les checkpoints restent internes. Le bloc 2 est toujours ouvert ; aucun nouveau livrable partiel ne doit etre emis.


## Travail interne ulterieur, non livre
Voir INTERNAL_PROGRESS.md. Point de travail actif : bloc2_internal/current. Bloc 2 toujours ouvert ; ne pas generer de remise partielle.

## Poursuite interne : récupération, PIN personnel et réauthentification

Aucune livraison utilisateur ni clôture de bloc. L’utilisateur demande désormais le silence jusqu’à la fin d’un bloc ; ne pas émettre de mise à jour intermédiaire ni prétendre travailler entre les échanges.

### Travail implémenté dans les sources
- Récupération du mot de passe propriétaire par code de secours hors ligne 256 bits, lié au propriétaire, usage unique, expiration explicite d’un an, empreinte seule persistée. Création après réauthentification. Consommation, remplacement du vérificateur et audit dans la même transaction. Connexion normale requise ensuite, toutes les sessions invalidées.
- Aucun contournement si le code n’a pas été créé à l’avance. Refus de remplacer silencieusement une clé Android perdue. Ce parcours ne restaure ni les données supprimées ni une clé Keystore perdue.
- Code affiché transitoirement, jamais dans SavedState ni journal. Effacement des tableaux à la fermeture, au verrouillage et sur résultat périmé ; pas de garantie d’effacement des chaînes Compose.
- Relecture de la baseline : USR-002 exige un PIN personnel créé par l’employé. Capacité ajoutée : PIN de 6 à 12 chiffres, dérivé et enveloppé par Keystore avec contexte distinct, compteur d’échecs commun au mot de passe. Création/changement par l’utilisateur après confirmation de son propre mot de passe. Un reset de mot de passe désactive le PIN. Biométrie non implémentée, aucune option factice.
- Réauthentification explicite du propriétaire pour l’administration sensible. Approbation en mémoire de deux minutes mesurées sur horloge monotone, liée au jeton. L’interface redemande le mot de passe pour chaque formulaire sensible. Une réauthentification refusée retire l’approbation antérieure. La connexion seule ne suffit pas.
- Schéma d’accès interne v4 : migration v1->v2 (audit), v2->v3 (récupération), v3->v4 (PIN). Schéma commercial v3 inchangé. Pas de suppression ni de réécriture des identifiants historiques.

### Preuves réellement exécutées
112 tests sources/SQL/outillage réussis. Cette suite comprend l’exécution JVM du code de production commercial (8 scénarios), de récupération (15), de politique PIN (13) et de fenêtre de réauthentification (10), plus les contrôles statiques et SQL. Ne pas additionner ces sous-scénarios au total de tests Python comme s’il s’agissait de tests Android.
28 fichiers Kotlin sans erreur de grammaire. 64 requêtes littérales du dépôt d’accès préparées sur SQLite v4. Les migrations sont exercées en SQLite Python, dont conservation des comptes et des vérificateurs.
27 tests Android de sécurité/migration fournis, NON exécutés. Aucun APK, aucune compilation Kotlin/Compose, aucune recette native. Les résultats JVM historiques de sessions restent dans les preuves antérieures ; ne pas les présenter comme une nouvelle exécution.

### Limites avant clôture
Protection intégrale des bases non terminée ; architecture et cycle de vie des formulaires encore partiels ; biométrie facultative non développée ; temporisation persistante encore fondée sur l’heure civile ; revue sécurité et recette Android non effectuées. Gradle/SDK non disponibles. Le code de secours ne couvre pas la perte de clé. Le choix de durée d’un an et le parcours de conservation doivent être validés en recette. Les schémas internes v3/v4 n’ont jamais été livrés.
Ne pas renommer ce point de travail en Bloc 2 terminé. Ne pas créer de ZIP/HTML partiel. VersionCode de livraison à incrémenter seulement à la prochaine vraie remise.

## Poursuite interne : état commercial et cycle de vie des formulaires

33 champs d’écran (panier, filtres, pagination, vues, sélection client, onglets et formulaire) sont portés par CommerceWorkspaceState dans CommerceViewModel. Le ViewModelStore commercial appartient désormais au contrôleur d’accès conservé par l’activité, pas à une composition jetable. Le dépôt commercial est créé paresseusement dans la factory : pas de dépôt supplémentaire inutilisé à chaque rotation.
Le verrouillage, l’expiration et le changement de jeton effacent l’espace commercial et son formulaire. Le contrôleur d’accès est capturé comme variable locale pour éviter une référence implicite à l’ancienne activité dans les callbacks conservés. Les formulaires n’ont pas de Context Android dans leur modèle.
Les valeurs et erreurs de formulaire sont conservées en mémoire de session ; elles ne sont plus recréées à chaque composition. Un échec asynchrone laisse le formulaire ouvert avec son erreur ; la fermeture intervient après succès. La validation est désactivée pendant l’opération. La restauration initiale du brouillon ne remplace plus un panier vivant après rotation. Les valeurs sont effacées à la fin de session.

Preuves : 121 tests sources/SQL/outillage réussis ; 31 fichiers Kotlin analysés grammaticalement. Cinq tests Android supplémentaires d’espace commercial/formulaires sont fournis, non exécutés. Le dépôt commercial est identique octet pour octet à celui du checkpoint CP-BLOC02B. Les contrôles statiques du raccordement utilisent maintenant le nom local security plutôt que l’accès implicite à l’activité ; aucune garantie de permission n’a été retirée.

Ces modifications ne sont pas une recette de rotation sur appareil ni une preuve d’absence de fuite mémoire. La compilation Android, le chiffrement intégral et la revue native restent ouverts. La découverte des outils disponibles n’a pas fourni de compilation distante. Les tentatives de consultation des sources SQLCipher n’ont pas fourni de contenu exploitable ; les références de conception sont marquées à vérifier. Aucune intégration native aveugle ou migration destructive n’a été activée.
Aucun bloc clôturé, aucun livrable partiel généré, aucun travail en arrière-plan planifié.


## Blocage de livraison confirme
Voir ../verification/DELIVERY_BLOCKER.md. Aucun acces de compilation Android disponible ; aucune remise partielle autorisee. Les modifications internes sont conservees, pas livrees comme bloc termine.


## Remise Bloc 2 · 21 novembre 2026 · version 0.0.19-BLOC02

Instruction actualisée : le propriétaire autorise explicitement la livraison sans validation Android locale. Cette autorisation remplace le blocage de remise lié à l’APK, pas les exigences de sincérité ou de conservation des données.

Les sources livrées regroupent l’architecture commerciale et son état de session, les formulaires conservés après erreur/rotation, l’organisation et les accès, le PIN personnel, la récupération du propriétaire et le chiffrement des deux bases par SQLCipher. La migration exporte vers un candidat chiffré, vérifie intégrité/schéma/version/contenu, engage atomiquement la bascule puis retire logiquement l’ancien fichier en clair. Les clés de base sont aléatoires, distinctes et enveloppées par Keystore. Pas de base vide recréée en cas de clé/fichier manquant.

Preuves de remise : 136 tests sources/SQL/outillage réussis, dont 10 tests SQLCipher réels sous Linux ; 43 contrôles JVM de sécurité séparés réussis ; 34 fichiers Kotlin sans erreur de grammaire. 101 tests Android fournis mais non exécutés. Aucune compilation, aucun APK, aucune recette native ou acceptation utilisateur revendiqués.

Source de reprise : cette archive Bloc 2. Lire RAPPORT_BLOC_2.md et evidence/BLOC02/BLOC02_STATUS.json. Les notes internes antérieures décrivent les étapes historiques, pas le statut final de cette remise. Les réserves natives sont dans RECETTE_BLOC_2.md. Aucun Bloc 3 commencé.


## Reprise Bloc 3 · catalogue et approvisionnements · travail interne

Le propriétaire demande de passer au bloc suivant si le Bloc 2 est terminé. Interprétation conservatrice : poursuivre depuis les sources Bloc 2 remises, avec la réserve native explicitement autorisée et documentée ; ne pas convertir cette autorisation en compilation réussie ou en acceptation utilisateur. Le ZIP et l’enveloppe Bloc 2 livrés ne sont pas modifiés.

Source de travail active : /mnt/data/work/bloc3_internal/current. Bloc 3 NON terminé, aucune livraison partielle produite. Aucune exécution en arrière-plan.

Références relues : décisions actives CAT-001..004, PKG-001, LOT-001, BUY-001..002 et SUP-001 ; master actif §§21-23 ; prompt maître UX. Le modèle reste un attribut facultatif ; fournisseur/lot/coût sont séparés de l’identité catalogue. L’import complet et les comptes fournisseurs sont des dépendances transversales des blocs prévus, pas des fonctions déclarées achevées ici.

Travail réellement codé : CatalogPolicy.java, noyau sans Android pour identité de variantes, prix hérité ou spécifique, catégories sans cycle, conversions rationnelles exactes et partitions de réception. Quantité native et libellé saisis restent inchangés. Les conversions estimées ne peuvent pas devenir du stock disponible sans vérification. Pas d’arrondi silencieux à la précision du stock existant. Les accents sont ignorés pour la recherche mais conservés pour l’identité des variantes.

Schéma additif et reprise historique préparés dans drafts/bloc3/ : catégories, familles, variantes/SKU, alias, conditionnements, annuaire fournisseurs, détails de lots/lignes et instantanés natifs immuables. Les anciens identifiants products sont conservés comme SKU ; aucune fusion de fournisseurs, variante ou conversion n’est devinée. Les portées magasin et l’absence de cycles sont testées. Ce schéma est STAGÉ, pas encore activé dans CommerceDb : ne pas le présenter comme intégré aux écrans.

Preuves : suite de 154 tests sources/SQL/outillage réussis. Elle inclut 17 tests SQLite du schéma préparé et un test JVM exécutant 35 scénarios du noyau catalogue, ainsi que les 136 tests précédents. Ces chiffres ne sont pas des tests Android. Journaux : ../verification/tests.log.

Prochain travail requis : durcir tous les chemins de mise à jour des contraintes du schéma ; raccorder les migrations et le dépôt transactionnel avec autorisations/audit/idempotence ; intégrer catalogue, variantes, conditionnements, fournisseurs, achat direct et commandé dans les écrans de la charte ; conserver les parcours vente/stock et tester les migrations sur bases chiffrées. Ne pas livrer de bloc partiel ou prétendre qu’un noyau isolé constitue le Bloc 3 terminé.
