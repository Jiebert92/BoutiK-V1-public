# CP-BLOC02A : poursuite du bloc 2

Version source : 0.0.17-CP-BLOC02A, versionCode 17. Date : 21 novembre 2026.
Reprise cumulative de CP-BLOC02. Baseline v6.2 et charte CP-OP11 conservées.

## Verdict
Le bloc 2 progresse mais n’est PAS clôturé. Cette remise contient des corrections et des fonctions d’administration supplémentaires, avec de nouvelles preuves d’exécution JVM. Aucun APK ni compilation de l’application Android n’est produit ici. Ne pas utiliser avec des données commerciales réelles.

## Travail intégré
### Architecture et sessions
- SessionLedger.java : registre en mémoire, horloge monotone injectée, expiration après 15 minutes sans contrôle d’accès et durée absolue de 8 heures. Les limites exactes sont inclusives.
- AccessRequestGate.java : une requête d’accès à la fois, refus des doubles clics et des doubles terminaisons, invalidation des résultats anciens après verrouillage ou changement de génération.
- PasswordHasher.java : extraction du code de production de dérivation et comparaison pour pouvoir le compiler et l’exécuter sur JVM sans SDK Android.
- SecurityViewModel réécrit : résultats immuables, publication Compose sur le thread principal, aucune lecture de l’état Compose depuis le worker.
- Nettoyage des tableaux de mots de passe également après rejet, annulation avant exécution et erreur. Cela ne garantit pas l’effacement des chaînes internes aux champs Compose.

### Authentification et sécurité
- La connexion, le changement personnel de mot de passe et la réauthentification du propriétaire partagent le compteur d’échecs. Le changement de mot de passe n’est plus une voie d’essais non limitée.
- Mot de passe personnel différent de l’ancien ; modification du vérificateur et événement d’audit dans une transaction.
- PBKDF2-HMAC-SHA256 à 600 000 itérations, sel aléatoire 128 bits, sortie 256 bits et comparaison MessageDigest.isEqual conservés. Le vérificateur reste enveloppé par Android Keystore.
- Aucune réinitialisation automatique en cas d’erreur de clé ou de déchiffrement.

### Administration et ergonomie
- Édition des profils personnalisés depuis l’interface, avec reprise des droits et motif. Profils standards protégés.
- Consultation des rattachements réels utilisateur/établissement/profil ; préremplissage d’un accès existant lors de sa modification.
- Réinitialisation du mot de passe d’un autre utilisateur par le propriétaire, après réauthentification : motif obligatoire, révocation des sessions et changement obligatoire du mot de passe temporaire.
- Aucun parcours de récupération du propriétaire n’est ajouté ; le propriétaire ne peut pas se réinitialiser par ce mécanisme.
- Modification du nom, du code et du métier d’un établissement avec motif et conservation de son identifiant. Rafraîchissement du libellé de la session courante.
- Validation locale des formulaires avant fermeture pour les erreurs simples. Les erreurs asynchrones restent affichées dans la page ; la conservation intégrale du formulaire après erreur de dépôt reste à améliorer.
- Correction du décalage entre l’ordre des textes explicatifs des métiers et l’ordre réel des cinq métiers.
- Relief clair/sombre, pagination et aides progressives de la remise précédente conservés. Pas de nouvelle identité visuelle ni de données commerciales fictives injectées.

## Vérifications réellement exécutées
| Vérification | Résultat | Ce que cela ne prouve pas |
|---|---|---|
| Compilation des trois classes Java de production | Réussie avec javac --release 17 | Pas une compilation Kotlin/Android |
| Scénarios JVM sur ces classes | 34 réussis | Pas d’exécution Android Keystore |
| Vecteur PBKDF2 comparé à Python hashlib | Réussi | Pas un audit cryptographique complet |
| Suite sources/outillage/SQLite | 70 tests réussis | Pas 70 tests Android |
| Analyse grammaticale Kotlin | 25 fichiers sans erreur | Pas une vérification des types Kotlin/Compose |
| Ressources XML | Analyse réussie | Pas de rendu natif |
| Requêtes commerciales littérales | 66 préparées dans SQLite | Pas de recette commerciale Android |
| Tests Android de sécurité ajoutés | 12 fournis | NON exécutés |
| Compilation de l’application Android | BLOQUÉE avant compilation | Gradle 9.1.0 absent ; aucun APK |

Les 70 tests comprennent les 46 contrôles historiques, 16 tests SQL d’accès et 8 contrôles de raccordement. Les 34 scénarios JVM portent sur le code Java de production, pas sur une réimplémentation Python. Les tests utilisent uniquement des identifiants et phrases de passe synthétiques.
Les 12 nouveaux tests Android couvrent rattachement historique, changement obligatoire, refus de droits, isolation magasin, révocation, désactivation, édition de profil, limitation des essais, réinitialisation et renommage. Ce sont des scénarios fournis, pas des résultats acquis.
Preuves : evidence/CP-BLOC02A/jvm-tests.log, jvm-verification.json, source-sql-tests.log, static-validation.json et native-build.log.

## Traitement des trois échecs statiques précédents
Aucun test supprimé. L’assertion du raccourci reconnaît le relief ajouté. Les empreintes historiques des commandes sont conservées en normalisant uniquement la ligne précise du contrôle de provenance produit ; un nouveau test exige cette ligne exactement une fois. La protection du dépôt compare les commandes publiques inchangées plutôt que le fichier complet modifié par les gardes et la projection. Ces gardes et cette projection disposent de contrôles de raccordement dédiés. Cela ne remplace pas la recette métier native.

## Conservation des données
Schémas commercial v3 et d’accès v1 inchangés dans cette tranche. Identifiant d’application, noms des bases et identifiants historiques conservés. Aucun effacement de données ni réinitialisation automatique.
Installer en mise à jour avec la même signature, sans désinstaller ni effacer les données. Conserver une copie de données de test. Si le propriétaire a déjà été créé en CP-BLOC02, conserver ses identifiants.

## Limites et reste du bloc 2
- Bases SQLite non chiffrées intégralement ; récupération du propriétaire et restauration après perte de clé absentes. Le Keystore ne chiffre pas à lui seul toute la base.
- Architecture commerciale de MainActivity et états commerciaux encore partiels : le nouveau ViewModel d’accès ne constitue pas la refonte complète.
- Une entreprise locale avec plusieurs établissements, pas une gestion multi-entreprises complète ni une vue consolidée.
- Recette native, tests de cycle de vie, performances, accessibilité et conformité visuelle sur appareil non exécutés.
- La limitation persistante des essais utilise encore l’heure civile ; résistance à sa modification manuelle à durcir. Les sessions utilisent une horloge monotone.
- Atomicité d’une révocation concurrente avec une commande commerciale en cours, entre les deux bases, à éprouver et durcir. Une commande déjà autorisée peut finir avant la prise d’effet d’un verrouillage. Rejeter un résultat UI ne signifie pas annuler une transaction déjà engagée.
- Pagination locale sur les listes chargées : les limites de lecture préexistantes et les performances sur gros catalogue restent à traiter.
- Résistance à un appareil compromis non établie ; aucune certification de sécurité.

## Prochaine étape
Compiler l’application Android et exécuter les tests existants et les 12 tests de sécurité ajoutés, puis corriger les erreurs natives éventuelles. Achever le découpage commercial, la protection des données et la récupération sécurisée avant de déclarer le bloc 2 terminé. Le bloc 3 n’est pas engagé. L’autorisation d’enchaîner reste valable mais ne vaut pas validation des blocs incomplets.
