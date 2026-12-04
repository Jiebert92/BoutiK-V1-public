# Bloc 2 · Architecture, organisation et sécurité

**Version source : 0.0.19-BLOC02 · versionCode 19**  
**Date de remise : 21 novembre 2026**

## 1. Nature de la remise

Cette remise cumulative remplace les checkpoints techniques précédents pour la reprise du développement. Elle regroupe l’implémentation du socle local du Bloc 2, les corrections de cycle de vie commercial et l’intégration du chiffrement des deux bases. Elle est livrée sans compilation ni recette Android, conformément à l’autorisation explicite du propriétaire. Aucun APK n’est annoncé ou inclus.

Il faut distinguer **code implémenté**, **contrôles exécutés ici** et **validation sur appareil**. Les deux premiers sont décrits ci-dessous. La troisième n’a pas été effectuée et la remise ne vaut ni certification de sécurité, ni acceptation utilisateur, ni autorisation de mise en production.

## 2. Périmètre livré

### Architecture et état commercial
- Exécution des commandes commerciales et actualisation des données dans CommerceViewModel et CommerceCommandEngine, hors de la composition de l’écran.
- Requêtes de lecture dédiées, avec arguments figés avant le passage en tâche de fond.
- Distinction entre écriture réussie et échec d’actualisation, pour ne pas inviter à répéter une vente ou un paiement déjà enregistré.
- État commercial de session regroupé : panier, filtres, pagination, sélection client, onglets, vues et formulaire. Trente-trois champs sont portés par CommerceWorkspaceState.
- Conservation de cet état lors des changements de configuration par un ViewModelStore appartenant au contrôleur d’accès. Pas de persistance des données sensibles dans un Bundle ou SavedState.
- Valeurs et erreurs de formulaire conservées pendant une opération ; fermeture après succès, maintien après échec et soumission désactivée pendant l’attente.
- Invalidation des retours tardifs et effacement de l’espace commercial à la fin de session. Le dépôt commercial est créé paresseusement, sans nouvelle instance inutilisée à chaque rotation.

### Entreprise, établissements et utilisateurs
- Entreprise locale, établissements et rattachements d’utilisateurs.
- Modification des libellés, codes et métiers sans changement des identifiants historiques.
- Compte propriétaire protégé, utilisateurs activables/désactivables, profils standards et profils personnalisés.
- Consultation des droits réels et administration des rattachements. Les contrôles sont appliqués au dépôt, pas uniquement à l’affichage des boutons.
- Conservation de l’écran de première configuration comme parcours de l’application, avec connexion et espace d’administration dans la charte existante.

### Authentification et sessions
- Mots de passe dérivés avec sel et PBKDF2 ; vérificateurs enveloppés par Android Keystore.
- Changement obligatoire du mot de passe temporaire, changement personnel et réinitialisation d’un autre utilisateur par le propriétaire réauthentifié.
- PIN personnel de 6 à 12 chiffres, créé par l’utilisateur après confirmation de son propre mot de passe. Les chiffres identiques et suites simples sont refusés. Le PIN et le mot de passe partagent le compteur de tentatives ; le PIN n’autorise pas à remplacer la réauthentification par mot de passe pour les actions sensibles.
- Un remplacement du mot de passe désactive le PIN précédent. La biométrie n’est pas ajoutée : elle reste une extension facultative, sans commande factice.
- Réauthentification explicite pour l’administration sensible. Approbation courte, liée au jeton et mesurée sur horloge monotone ; l’interface redemande le mot de passe pour chaque formulaire concerné.
- Une opération commerciale déjà engagée peut se terminer ; les nouvelles sont refusées après révocation ou verrouillage. Les brouillons sont également contrôlés.

### Récupération du propriétaire
- Création ou renouvellement d’un code de secours hors ligne après réauthentification.
- Secret aléatoire de 256 bits ; seule une empreinte liée à l’utilisateur est enregistrée.
- Code à usage unique, valable un an, affiché une seule fois. Le renouvellement invalide l’ancien code.
- Limitation séparée des tentatives de récupération, sans bloquer la connexion normale.
- Remplacement du mot de passe, consommation du code et audit dans la même transaction. Toutes les sessions sont invalidées ; une connexion normale est nécessaire ensuite.
- **Le code doit avoir été créé à l’avance et conservé hors de l’appareil. Il récupère un mot de passe oublié sur cet appareil, pas une base supprimée ni une clé Keystore perdue.** Aucun contournement de propriété ni réinitialisation destructive n’est ajouté.

### Chiffrement intégral des bases locales
- Les bases d’accès et de commerce utilisent désormais un adaptateur SQLCipher commun, avec une phrase secrète aléatoire distincte par base, enveloppée par Android Keystore.
- Les enveloppes sont écrites atomiquement dans l’espace exclu des sauvegardes automatiques. Aucune clé de base n’est inscrite dans le code ou les journaux.
- Migration de l’ancienne base en clair par export vers un nouveau fichier chiffré, sans conversion destructive en place.
- Vérification d’intégrité, des clés étrangères, du schéma, de la version et d’une empreinte du contenu avant engagement de la bascule.
- Préservation explicite de user_version et auto_vacuum, qui ne sont pas tous transférés automatiquement par l’export.
- Marqueur de bascule atomique, verrou de fichier et reprise d’un candidat interrompu. La source en clair reste présente jusqu’à vérification et engagement de la copie.
- Suppression logique de l’ancien fichier et de ses journaux après vérification. **L’effacement physique garanti sur mémoire flash n’est pas revendiqué.**
- Clé ou fichier engagé manquant, corruption ou incohérence : arrêt explicite et conservation des fichiers, sans création silencieuse d’une base vide. Le gestionnaire de corruption par défaut susceptible de supprimer un fichier n’est pas utilisé.
- Dépendances ajoutées : net.zetetic:sqlcipher-android:4.12.0 et androidx.sqlite:sqlite:2.5.2. Leur intégration Android reste à compiler dans l’environnement de validation.

### Traçabilité et interfaces
- Historique structuré avant/après des changements de droits, profils, activation et établissements, avec auteur, date, cible et motif.
- Événements de réauthentification, PIN et récupération sans mot de passe, code, vérificateur ni jeton dans le journal.
- Conservation des composants de relief clair/sombre et des compositions existantes ; les nouveaux parcours utilisent les dialogues, champs et aides discrètes du système visuel.
- Aucun nouveau métier ni fonctionnalité des Blocs 3 à 9 n’est ajouté dans cette remise. La conformité graphique native n’a pas été recontrôlée sur appareil.

## 3. Contrôles réellement exécutés

| Vérification | Résultat et portée |
|---|---|
| Suite sources, SQL et outillage | 136 tests réussis, aucun échec ni test ignoré lors de cette exécution. |
| Chiffrement réel sous Linux | 10 tests SQLCipher natifs inclus dans les 136 : export des schémas, données, triggers, index, BLOB, séquences, WAL, versions, refus de mauvaise clé, détection de corruption et illisibilité par SQLite non chiffré. |
| Noyau de sécurité JVM | 43 contrôles sur le code Java de production et un vecteur PBKDF2 indépendant réussis, exécutés séparément. |
| Autres scénarios JVM | La suite de 136 inclut l’exécution de 8 scénarios commerciaux, 15 de code de secours, 13 de politique PIN et 10 de réauthentification. Ne pas les additionner une seconde fois au total de 136. |
| Grammaire Kotlin | 34 fichiers analysés sans erreur de grammaire. Ce n’est pas une compilation ni une vérification des types ou des API Android. |
| Tests Android fournis | 101 tests instrumentés présents, dont sécurité, migrations, stockage chiffré, état commercial et parcours existants. Non exécutés ici. |
| Compilation, APK, recette visuelle | Non effectués. Aucun résultat positif inventé. |

Les tests Linux exercent réellement SQLCipher 4.12.0 Community et le SQL de migration. Ils ne constituent pas une exécution de l’adaptateur Android, d’Android Keystore ou du système de fichiers d’un téléphone. Les preuves sont dans evidence/BLOC02/ ; les preuves des anciens checkpoints restent historiques.

## 4. Conservation et versions

- Schéma d’accès : version 4, avec migrations successives audit, récupération et PIN.
- Schéma commercial : version 3 conservée. Les changements de cette remise concernent l’adaptateur de stockage, l’architecture d’exécution et l’état d’interface, pas une réécriture des opérations commerciales.
- Les anciens identifiants et comptes ne sont pas recréés. Le premier rattachement des données historiques demeure explicite.
- Les sources et références cumulatives sont incluses. Les anciens rapports ne décrivent pas la présente version ; lire en premier ce rapport et README.md.

## 5. Validation Android restant à effectuer

Cette liste est une réserve de validation, pas une prétention de tests réussis :
1. Résoudre les dépendances, compiler debug, exécuter les tests unitaires et lint.
2. Exécuter les 101 tests instrumentés sur Android, dont migration réelle depuis la version précédente et perte simulée de clé.
3. Vérifier démarrage neuf et mise à jour, accès propriétaire/employé, changement de boutique, révocation, PIN, code de secours et reconnexion.
4. Rejouer vente, règlement, inventaire et brouillon avec rotation et verrouillage pendant l’attente.
5. Vérifier les thèmes clair/sombre et les formats smartphone/tablette, notamment le relief, les dialogues et la compacité.
6. Contrôler les interruptions de migration, l’espace disque insuffisant, les performances et les messages d’erreur sur appareil.

Une erreur de compilation ou d’exécution éventuellement découverte devra être corrigée ; la présente remise n’est pas certifiée compilable. Le choix de durée du code de secours, la temporisation fondée sur l’heure civile pour les essais persistants et le comportement sur appareil compromis nécessitent une revue de sécurité avant production. Les sessions et approbations utilisent une horloge monotone ; aucune résistance absolue à un appareil rooté ou à une manipulation de l’heure n’est revendiquée.

## 6. Précautions pour les essais

- Tester d’abord sur un appareil ou un profil de test, avec des données non irremplaçables. La migration chiffrée Android n’a pas été exécutée ici.
- Conserver l’installation et la clé de signature existantes si l’objectif est une mise à jour. Ne pas désinstaller pour contourner une erreur.
- Après migration, l’ancienne application ne sait pas lire les fichiers chiffrés. Un retour à l’ancien APK n’est pas une procédure de restauration.
- Le code de secours ne remplace pas une sauvegarde. La sauvegarde/restauration portable et la récupération après perte d’appareil relèvent du Bloc 9 ; elles ne sont pas simulées ici.
- Le projet conserve son applicationId historique. Les captures système sont protégées par FLAG_SECURE déjà présent dans l’application.

## 7. Livrables et reprise

- Opaline_Bloc_2_Sources.zip : projet cumulatif, références, tests, preuves et documents actualisés.
- Opaline_Bloc_2_Livraison.html : enveloppe autonome contenant le même ZIP, le rapport et les empreintes ; extraction locale sans service externe.
- Rapport_Bloc_2.md : présent rapport.
- SHA256_Bloc_2.txt : empreintes des trois fichiers remis.

Le prochain bloc prévu est le Bloc 3, catalogue et approvisionnements. Aucun développement du Bloc 3 n’est déclaré commencé dans cette remise. Les contrats et points d’extension des futures sauvegardes, licences et synchronisations restent documentés ; ces moteurs ne sont pas prétendus développés.

## 8. Références techniques utilisées pour le stockage

- API SQLCipher : https://www.zetetic.net/sqlcipher/sqlcipher-api/
- SQLiteOpenHelper SQLCipher : https://github.com/sqlcipher/sqlcipher-android/blob/master/sqlcipher/src/main/java/net/zetetic/database/sqlcipher/SQLiteOpenHelper.java
- SQLiteDatabase SQLCipher : https://github.com/sqlcipher/sqlcipher-android/blob/master/sqlcipher/src/main/java/net/zetetic/database/sqlcipher/SQLiteDatabase.java
- Artefact 4.12.0 : https://central.sonatype.com/artifact/net.zetetic/sqlcipher-android/4.12.0

Ces références fondent les choix d’API et de migration ; elles ne remplacent pas la compilation de la version épinglée. Les avis de licence des dépendances restent applicables.
