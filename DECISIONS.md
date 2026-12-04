# Décisions actives CP-BLOC02A
Baseline v6.2 et charte CP-OP11 inchangées. Extraction de trois composants Java/JVM au sein du module Android natif pour tester le code de production sans SDK. Aucun WebView. Schémas inchangés. Réinitialisation d’un autre utilisateur par propriétaire réauthentifié, jamais récupération du propriétaire par ce chemin. Preuves JVM/SQL/sources distinctes de la recette Android. Bloc 2 non clôturé.

CP-BLOC02B : les transactions engagées peuvent finir avant révocation ; les nouvelles sont refusées après celle-ci. Sérialisation locale, pas annulation rétroactive. Migration d’accès v1->v2 sans invention d’historique. Bloc 2 toujours ouvert.

Travail interne : code de secours préémis à usage unique et expiration explicite ; pas de récupération après perte de clé. PIN personnel conforme à la capacité USR-002, mot de passe de secours conservé. Réauthentification sensible indépendante de la connexion. Aucun de ces ajouts n’est accepté sur la seule base des tests JVM.


## Remise Bloc 2 · 21 novembre 2026 · version 0.0.19-BLOC02

Instruction actualisée : le propriétaire autorise explicitement la livraison sans validation Android locale. Cette autorisation remplace le blocage de remise lié à l’APK, pas les exigences de sincérité ou de conservation des données.

Les sources livrées regroupent l’architecture commerciale et son état de session, les formulaires conservés après erreur/rotation, l’organisation et les accès, le PIN personnel, la récupération du propriétaire et le chiffrement des deux bases par SQLCipher. La migration exporte vers un candidat chiffré, vérifie intégrité/schéma/version/contenu, engage atomiquement la bascule puis retire logiquement l’ancien fichier en clair. Les clés de base sont aléatoires, distinctes et enveloppées par Keystore. Pas de base vide recréée en cas de clé/fichier manquant.

Preuves de remise : 136 tests sources/SQL/outillage réussis, dont 10 tests SQLCipher réels sous Linux ; 43 contrôles JVM de sécurité séparés réussis ; 34 fichiers Kotlin sans erreur de grammaire. 101 tests Android fournis mais non exécutés. Aucune compilation, aucun APK, aucune recette native ou acceptation utilisateur revendiqués.

Source de reprise : cette archive Bloc 2. Lire RAPPORT_BLOC_2.md et evidence/BLOC02/BLOC02_STATUS.json. Les notes internes antérieures décrivent les étapes historiques, pas le statut final de cette remise. Les réserves natives sont dans RECETTE_BLOC_2.md. Aucun Bloc 3 commencé.
