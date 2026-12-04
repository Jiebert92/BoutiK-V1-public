# Chiffrement intégral : étude interne, pas une implémentation livrée

Références officielles à vérifier avant intégration :
- https://github.com/sqlcipher/sqlcipher-android/blob/master/README.md
- https://www.zetetic.net/sqlcipher/sqlcipher-api/
- https://www.zetetic.net/sqlcipher/sqlcipher-for-android-migration/
- https://github.com/sqlcipher/sqlcipher-android/blob/master/sqlcipher/src/main/java/net/zetetic/database/sqlcipher/SQLiteOpenHelper.java

L’API actuelle est net.zetetic.database.sqlcipher ; le chargement natif doit précéder les opérations. Le constructeur du helper peut recevoir le secret. Une base SQLite en clair doit être exportée vers une base chiffrée, puis vérifiée avant bascule. L’export ne doit pas être assimilé à une simple modification de clé d’une base en clair.

Aucune dépendance SQLCipher n’a été ajoutée à l’application sans pouvoir compiler et vérifier la migration. Aucune base utilisateur n’a été convertie, renommée ou supprimée. Aucun chiffrement intégral n’est déclaré terminé. Une intégration aveugle avec bascule destructive ne respecterait pas le cadre de conservation des données.

Préconditions de la future implémentation : clé de données aléatoire enveloppée par Keystore, refus de régénérer une clé manquante pour une base existante, migration à copie vérifiée, reprise après interruption, vérification du schéma/version/contenu et intégrité, traitement des journaux WAL et des anciennes copies en clair, stratégie de sauvegarde/récupération distincte du simple reset de mot de passe.

Blocage environnement confirmé : ni Gradle ni SDK/adb détectés dans les emplacements vérifiés ; téléchargement officiel Gradle 9.1.0 refusé HTTP 403. Pas de SQLCipher Python installé. Ces limites ne constituent pas une preuve d’exécution Android.

Les tentatives de consultation externe n’ont pas fourni de contenu exploitable dans cet environnement. Ces liens ne sont pas une preuve de conformité ni de vérification des API.
