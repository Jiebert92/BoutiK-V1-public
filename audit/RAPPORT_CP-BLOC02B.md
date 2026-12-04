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
