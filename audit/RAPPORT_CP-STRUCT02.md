# Rapport mis à jour : CP-STRUCT02

Version source : 0.0.15-CP-STRUCT02. Reprise cumulative de CP-AUDIT01.

## Verdict
Les compositions structurelles décrites ci-dessous sont intégrées aux sources. La conformité visuelle et le fonctionnement Android ne sont PAS validés : aucune compilation, aucun APK ni test sur appareil. La première phase reste ouverte jusqu’à la recette native et à la validation du propriétaire.

## Modifications par écran
- Vente : catalogue en grille de tuiles, visuel produit, bouton circulaire d’ajout accessible, catalogue et panier à défilements séparés en tablette dès 720 dp ; accès explicite au panier et retour catalogue en compact. Client, retrait de ligne, prix négocié, validation, paiements et brouillon conservés.
- Stock : liste de synthèse et détail sélectionné ; deux panneaux en largeur étendue, navigation liste/détail en compact. Recherche, filtres et création de périmètre d’inventaire conservés. Les actions quarantaine, libération, mouvements, comptage et décision restent dans le détail. Les réceptions et la création de produits sont déplacées vers Achats, accessibles depuis Stock.
- Achats : destination réelle avec onglets Approvisionnements et Catalogue. Liste et détail des approvisionnements, fournisseur, lot, commandé, reçu, accepté/refusé à réception et attente actuelle. Création produit, déclaration d’approvisionnement, réception et décision réutilisent les commandes existantes. Les données affichées viennent de la base, pas de la maquette.
- Comptes : onglets Clients / À recevoir / Reçus ; recherche client ; cartes regroupant identité, solde et action. Création client, relevé, règlement et partage de reçu conservés. Aucun compte fournisseur fictif ajouté.
- Rapports : séparation de la synthèse d’activité et du panneau Coût complet estimé ; ce dernier indique explicitement que le moteur n’est pas développé. Filtres de période, calcul et partage du rapport conservés. Aucun montant de démonstration injecté.
- Alertes : cartes de priorités avec action contextualisée vers la caisse ou le filtre de stock correspondant. États vides explicites. Aucun faux cycle persistant de traitement ajouté.
- Autres : Plus devient une page de destinations ; Mon métier est un écran explicatif comme dans la référence, sans prétendre développer les moteurs métier. Factures et Journal utilisent des cartes de résultats en grille ; leurs recherches, filtres, pagination, consultation et partage restent raccordés. Accueil : activité et priorités réparties en panneaux adaptatifs. Titres des écrans secondaires harmonisés.
- Présentation partagée : composant de grille, espace de travail Vente, liste-détail, états vides, titres, faits libellé/valeur et politique de largeur. Le conteneur de page distingue les espaces bornés des pages défilantes pour éviter les défilements imbriqués non bornés. Les grandes polices repassent en composition empilée.
- Les corrections CP-AUDIT01 des Réglages, du masque photo et des dialogues sont conservées.

## Préservation des opérations et données
Schéma SQLite v3, identifiant d’application, nom de base et commandes métier conservés. L’adaptateur LocalCommerce est modifié uniquement dans la projection de lecture snapshot et dans StockItem pour exposer les métadonnées d’achat déjà persistées. Les cumuls accepté/refusé sont explicitement ceux du contrôle initial ; les décisions ultérieures ne réécrivent pas les réceptions.
Tous les noms d’actions repository présents avant la reprise sont encore raccordés après transformation. Ce contrôle statique ne remplace pas un test d’interaction.
Les anciens manifestes et rapports restent historiques. PROJECT_MASTER.md et le présent rapport prévalent pour cette version.

## Vérifications réellement exécutées
- 46 contrôles Python de sources/outillage réussis après les modifications.
- 18 fichiers Kotlin analysés sans erreur de grammaire par tree-sitter-kotlin. Ce n’est ni une compilation Kotlin, ni une vérification des types Compose.
- XML et références de ressources contrôlés ; préparation SQLite des instructions SQL et requêtes de lecture réussie.
- Empreinte de la charte CP-OP11 inchangée.
- Région des commandes du dépôt comparée à CP-AUDIT01 : inchangée. SQL et autres fichiers protégés vérifiés.
- Deux assertions historiques ont été adaptées sans suppression de test : le contexte d’alerte passe par un objet et une action générique ; le dépôt est comparé sur ses commandes plutôt que sur l’empreinte du fichier complet puisque la projection de lecture a été enrichie.
- Deux identifiants de tests historiques utilisant le mot souple open ont été renommés pour éviter une ambiguïté du parseur ; comportement de test inchangé.
- Les 216 tests métier Python réussis de la tranche précédente sont conservés comme preuve historique, pas présentés comme une nouvelle exécution.
- Tentative native : bloquée avant compilation, GRADLE_9_1_0_NOT_AVAILABLE. SDK et émulateur non disponibles. Le téléchargement de Gradle a été refusé par la politique réseau de l’environnement.

## Limites et points restant à valider
Aucune capture Android de cette version n’est disponible. Les captures incluses dans evidence/CP-AUDIT01 sont uniquement celles du HTML de référence, pas de l’application modifiée. Les compositions sont implémentées mais ne peuvent pas être certifiées identiques à la maquette sans rendu natif.
La navigation, le retour Android, les changements d’orientation, les grandes polices, le clavier, les petits écrans, les listes volumineuses et les six thèmes clair/sombre exigent encore une recette sur appareil. Les nouvelles grilles sont des compositions en lignes, non des listes virtualisées : la performance sur gros catalogue reste à mesurer.
Les interfaces de formulaires restent celles du composant partagé existant ; elles n’ont pas été toutes exécutées une par une sur appareil. Premier lancement, Caisse et Inventaires restent des parcours expérimentaux, non une UX de production certifiée.
Les manques fonctionnels du rapport CP-AUDIT01 restent ouverts : sécurité, authentification, chiffrement, sauvegarde, licences, synchronisation, moteur de coûts, comptes fournisseurs et modules métier avancés. Ils ne sont pas développés dans cette tranche de conformité structurelle.

## Recette à effectuer pour clore la phase
1. Compiler avec Gradle 9.1.0, JDK 17 et SDK 36 ; exécuter tests JVM, lint, migrations et tests instrumentés.
2. Rejouer vente anonyme/identifiée, brouillon, paiement, facture, caisse, règlement, réception, quarantaine et inventaire sur base de test existante.
3. Comparer les captures natives à CP-OP11 dans les trois formats et les six thèmes, clair/sombre ; corriger les écarts mesurés.
4. Remettre APK et preuves natives, puis obtenir la validation du propriétaire.
Aucune nouvelle phase fonctionnelle n’est autorisée ni commencée.
