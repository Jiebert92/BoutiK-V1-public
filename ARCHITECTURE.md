# Architecture constatée CP-BLOC02A
AccessPolicy : politique et modèles. SessionLedger : sessions, horloge monotone injectée. AccessRequestGate : requêtes UI et invalidation des résultats tardifs. PasswordHasher : dérivation/comparaison testées sur JVM. SecurityRepository : accès SQLite et administration. CredentialVault : enveloppe Android Keystore, non exécutée ici. SecurityViewModel : résultats immuables, publication principale, nettoyage des secrets. AccessScreens : parcours Compose.
LocalCommerce et MainActivity : socle commercial conservé, refonte complète non terminée. Aucun chiffrement intégral de SQLite, aucune récupération propriétaire, aucune synchronisation.

## CP-BLOC02B
SessionTransactionBoundary.java : frontière de transaction synchronisée sur SecurityRepository, partagée avec les mutations administratives. Ordre : LocalCommerce -> SecurityRepository. Aucun appel inverse autorisé.
SecurityViewModel expose un contrôle non bloquant du jeton actif ; effacement immédiat au verrouillage. SecurityEvent est structuré et rendu avec détail progressif. AccessDb v2 applique access_migration_1_2.sql. Aucun chiffrement intégral ni transaction distribuée ajouté.

## Travail interne ultérieur
CommerceViewModel/CommerceCommandEngine : file commerciale et distinction écriture/actualisation. CommerceQuery : requêtes de lecture immuables, arguments figés sur main.
RecoveryCode : code de secours 256 bits et empreinte liée à l’utilisateur. PersonalPinPolicy : validation PIN de production testée sur JVM. ReauthenticationWindow : approbation sensible monotone et liée au jeton.
SecurityRepository : récupération, PIN et réauthentification ; AccessDb v4 applique les trois migrations conservatrices. SecurityViewModel : code de secours transitoire, effacé sur verrouillage/résultat périmé. Aucun chiffrement intégral de SQLite ajouté.

## Poursuite interne : état commercial et cycle de vie des formulaires

33 champs d’écran (panier, filtres, pagination, vues, sélection client, onglets et formulaire) sont portés par CommerceWorkspaceState dans CommerceViewModel. Le ViewModelStore commercial appartient désormais au contrôleur d’accès conservé par l’activité, pas à une composition jetable. Le dépôt commercial est créé paresseusement dans la factory : pas de dépôt supplémentaire inutilisé à chaque rotation.
Le verrouillage, l’expiration et le changement de jeton effacent l’espace commercial et son formulaire. Le contrôleur d’accès est capturé comme variable locale pour éviter une référence implicite à l’ancienne activité dans les callbacks conservés. Les formulaires n’ont pas de Context Android dans leur modèle.
Les valeurs et erreurs de formulaire sont conservées en mémoire de session ; elles ne sont plus recréées à chaque composition. Un échec asynchrone laisse le formulaire ouvert avec son erreur ; la fermeture intervient après succès. La validation est désactivée pendant l’opération. La restauration initiale du brouillon ne remplace plus un panier vivant après rotation. Les valeurs sont effacées à la fin de session.



## Remise Bloc 2 · 21 novembre 2026 · version 0.0.19-BLOC02

Instruction actualisée : le propriétaire autorise explicitement la livraison sans validation Android locale. Cette autorisation remplace le blocage de remise lié à l’APK, pas les exigences de sincérité ou de conservation des données.

Les sources livrées regroupent l’architecture commerciale et son état de session, les formulaires conservés après erreur/rotation, l’organisation et les accès, le PIN personnel, la récupération du propriétaire et le chiffrement des deux bases par SQLCipher. La migration exporte vers un candidat chiffré, vérifie intégrité/schéma/version/contenu, engage atomiquement la bascule puis retire logiquement l’ancien fichier en clair. Les clés de base sont aléatoires, distinctes et enveloppées par Keystore. Pas de base vide recréée en cas de clé/fichier manquant.

Preuves de remise : 136 tests sources/SQL/outillage réussis, dont 10 tests SQLCipher réels sous Linux ; 43 contrôles JVM de sécurité séparés réussis ; 34 fichiers Kotlin sans erreur de grammaire. 101 tests Android fournis mais non exécutés. Aucune compilation, aucun APK, aucune recette native ou acceptation utilisateur revendiqués.

Source de reprise : cette archive Bloc 2. Lire RAPPORT_BLOC_2.md et evidence/BLOC02/BLOC02_STATUS.json. Les notes internes antérieures décrivent les étapes historiques, pas le statut final de cette remise. Les réserves natives sont dans RECETTE_BLOC_2.md. Aucun Bloc 3 commencé.
