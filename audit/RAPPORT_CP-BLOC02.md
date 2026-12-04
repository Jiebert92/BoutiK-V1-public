# CP-BLOC02 : rapport de remise cumulatif

## Statut honnête
Version source 0.0.16-CP-BLOC02, reprise de l’archive CP-STRUCT02 fournie par le propriétaire. Le propriétaire confirme avoir compilé et installé CP-STRUCT02 ; cette preuve utilisateur concerne la version précédente, pas celle-ci.
Le bloc 2 est intégré PARTIELLEMENT et reste NON VALIDÉ. Aucun APK produit ici. Ne pas utiliser cette version avec des données commerciales réelles. La remise est un checkpoint de développement, pas une certification de sécurité ou de conformité graphique.

## Corrections graphiques et ergonomiques intégrées
- Relief partagé : reflets sur le bord supérieur, assombrissement du bord opposé et ombres diffuses teintées. Application aux cartes, à la grande tuile, aux raccourcis circulaires et aux dialogues, en clair et sombre.
- La charte CP-OP11 reste inchangée. Le relief est un traitement de surface, pas une inclinaison des textes ou des zones tactiles.
- Pagination locale des listes de Stock, Achats/catalogue, Comptes, Alertes et destinations : quatre éléments par page. Les listes chargées restent soumises aux limites préexistantes du dépôt.
- Explications secondaires déplacées derrière Détails / En savoir plus ; aucune information financière essentielle ne doit être cachée.
- Configuration initiale en deux étapes : établissement, puis compte propriétaire. Connexion dédiée, changement de mot de passe, espace Équipe/Établissements/Profils/Historique.
- Le défilement reste disponible pour clavier, grands caractères et formulaires. La réduction des longs écrans n’est pas encore une recette exhaustive de tous les parcours.
- Pas de nouvelles animations ludiques développées ; le retour tactile et les transitions restent à affiner après validation native.

## Bloc 2 : éléments présents dans le code
Architecture : AccessPolicy et modèles sans dépendance Android ; SecurityRepository pour les accès ; CredentialVault pour les vérificateurs ; SecurityViewModel et état de présentation ; écrans Compose séparés. Le domaine commercial reste dans l’architecture antérieure : la séparation complète de MainActivity et des états commerciaux n’est PAS terminée.
Organisation : une entreprise locale, plusieurs établissements, codes uniques de trois caractères, rattachements utilisateur/établissement et profils standards ou personnalisés. Pas de gestion multi-entreprises complète, pas de vue globale consolidée ni synchronisation entre appareils.
Authentification : mot de passe local, PBKDF2-HMAC-SHA256 à 600 000 itérations, sel aléatoire, comparaison à temps constant ; vérificateur enveloppé par AES-GCM et Android Keystore. Aucun mot de passe par défaut. Les paramètres doivent être mesurés sur les appareils cibles.
Sessions : jetons en mémoire, expiration d’inactivité et absolue, verrouillage en arrière-plan, invalidation après changement des accès ou du mot de passe. Le comportement Android et les courses de cycle de vie restent à tester.
Droits : garde de session raccordée au dépôt commercial, vérification des droits à l’exécution, projection de lecture filtrée selon le profil et l’établissement, filtrage des destinations principales. Certaines actions peuvent encore être visibles avant refus par le dépôt ; l’ergonomie par rôle reste à compléter.
Administration : création utilisateur avec mot de passe temporaire à changer, activation/désactivation, attribution/retrait d’accès, création de profils personnalisés, création et sélection d’établissement. L’édition de profils existants existe dans le dépôt mais n’est pas exposée complètement dans l’interface.
Journal : événements de sécurité en table append-only avec interdiction SQL d’UPDATE/DELETE. Cela ne constitue pas un journal inviolable sur appareil compromis.
Protection : captures d’écran bloquées par FLAG_SECURE ; sauvegarde Android automatique déjà désactivée. La base commerciale et les métadonnées de la base d’accès ne sont PAS chiffrées intégralement.

## Conservation de l’existant et premier rattachement
Le schéma commercial v3 et les identifiants historiques sont conservés. Une base d’accès séparée est ajoutée. Le premier rattachement d’une boutique de test exige une confirmation du verrouillage Android de l’appareil ; cela prouve l’accès à l’appareil, PAS la propriété juridique de la boutique. Ce mécanisme de transition n’est pas une procédure de récupération de compte.
Sur une installation existante : installer en mise à jour, sans désinstaller et avec la même signature. Conserver une copie de test avant essai. Activer un verrouillage Android si la confirmation le demande. Choisir et conserver l’identifiant et la phrase de passe. Aucun mécanisme de récupération du compte propriétaire n’est livré : ne pas tester avec des données irremplaçables.
Le catalogue est désormais filtré par origine magasin ; l’ajout d’un approvisionnement vérifie aussi cette origine. Cette évolution doit être testée sur les données antérieures pour détecter les articles sans provenance attendue.

## Vérifications réellement exécutées
- Extraction et intégrité du ZIP reçu contrôlées.
- Analyse grammaticale des fichiers Kotlin : réussie, nombre exact dans evidence/CP-BLOC02/verification.json. Ce n’est pas une compilation ni un contrôle des types.
- XML Android : analyse réussie.
- Schéma d’accès initialisé dans SQLite et requêtes littérales du dépôt d’accès préparées ; requêtes commerciales préparées également. Cela ne teste pas Android Keystore ni les scénarios d’authentification.
- Suite historique de 46 contrôles de sources : 43 réussis, 3 échoués. Échecs conservés dans le journal, non masqués : empreinte/région des commandes modifiée par les gardes de sécurité et le contrôle de provenance ; assertion littérale des raccourcis modifiée par le traitement de relief. Ils doivent être remplacés par des tests de comportement plus robustes, sans supprimer les garanties métier.
- Aucun test de sécurité natif ou test d’interaction Android exécuté. Les anciens tests métier Python ne sont pas présentés comme une validation de cette version.
- Compilation native bloquée avant exécution : Gradle 9.1.0 absent. Aucun APK, aucun lint ni capture native de cette version.

## Ce qui reste avant de déclarer le bloc 2 terminé
1. Compiler, corriger les éventuelles erreurs de types/dépendances, exécuter lint et tests Android.
2. Ajouter/exécuter les tests de connexion, verrouillage, révocation, profils, refus d’accès, isolation, reprise après rotation et fermeture pendant une opération.
3. Vérifier la migration de la boutique existante sans perte, les paniers, les caisses et les produits historiques.
4. Achever le découpage architectural commercial et les états par ViewModel ; ne pas assimiler le seul nouveau ViewModel d’accès à la refonte complète.
5. Terminer l’édition des profils, la récupération sécurisée, le durcissement et la revue de sécurité indépendante.
6. Décider et implémenter la protection complète des données selon le cadrage, sans prétendre que le seul Keystore chiffre SQLite.
7. Recette visuelle clair/sombre et ergonomique smartphone/tablette ; vérifier le relief sur appareil et réduire les derniers écrans longs.

## Point de reprise
Le prochain travail doit terminer et valider ce checkpoint avant de déclarer le bloc 2 clos. L’autorisation d’enchaîner les blocs reste valable mais ne transforme pas les travaux partiels en travaux terminés. Le bloc 3 n’est pas engagé dans cette remise.
