# Maître cumulatif — CP-FUNC07

## Mandat actif
Poursuivre les fonctions sans rouvrir les décisions validées. Charte Opaline CP-OP11 inchangée. Les écarts du dégradé et des paramètres restent différés, pas acceptés comme conformes.
Ce point de reprise prévaut pour l’état courant ; les maîtres précédents sont conservés comme historique.

## Tranche intégrée aux sources
Version Android 0.0.11-CP-FUNC07, cumulative depuis CP-FUNC06.
- Inventaires multi-lignes persistants, de 1 à 100 approvisionnements du stock filtré.
- Création d’un dossier avec titre et périmètre figé ; quantité théorique et révision des mouvements relevées à la création.
- Saisie de chaque quantité disponible constatée avec motif ; sauvegarde en base sans ajustement immédiat.
- Reprise des 100 derniers dossiers de l’opérateur dans son magasin, y compris après fermeture.
- Validation globale : toutes les lignes doivent être comptées ; les écarts sont appliqués dans une seule transaction et le dossier devient non modifiable.
- Annulation motivée sans ajustement du stock ; dossier conservé et non supprimable.
- Contrôle optimiste de la révision du brouillon pour éviter l’écrasement d’une saisie concurrente.
- Contrôle des mouvements par approvisionnement : un aller-retour ramenant au même solde est détecté. Tout mouvement du compartiment disponible, attente ou quarantaine sur cet approvisionnement invalide le relevé.
- Actualisation explicite d’une ligne : nouveau relevé et effacement du comptage, confirmation RECOMPTER et recomptage requis.
- Confirmations VALIDER / ANNULER avant clôture, motif conservé au journal.
- Nouvelle table inventory_sessions ; migration additive de base version 1 ou 2 vers version 3, sans suppression des tables existantes. Migration Android écrite, non exécutée ici.
- Les commandes transactionnelles antérieures sont inchangées ; contrôles par empreintes de méthodes conservés.

## Contrôles réellement exécutés
184 tests métier/SQL Python réussis, dont 31 nouveaux sur les inventaires.
33 contrôles Python de sources et d’outillage réussis. Total : 217, aucun n’est une exécution Android.
65 requêtes SQL littérales et 4 requêtes de lecture partagées préparées via EXPLAIN. Ressources et XML contrôlés.
56 tests instrumentés Android et 22 tests JVM fournis, NON exécutés. Cette tranche ajoute 6 tests de dépôt et 2 tests de migration instrumentés.
Le lancement du gate natif a été interrompu pendant le calcul de l’empreinte des sources, avant tout build. Aucun résultat de compilation pour CP-FUNC07. Aucun APK produit.
L’environnement n’a pas de Gradle sur PATH ; les blocages Gradle des tranches précédentes restent historiques et ne constituent pas une preuve de compilation de cette tranche.
Les fixtures des tests sont synthétiques. Aucune donnée fictive injectée dans l’application.

## Limites importantes
L’inventaire porte uniquement sur AVAILABLE. Exclure physiquement attente et quarantaine du comptage ; ce n’est pas encore un inventaire de tous les compartiments.
Le périmètre contient des approvisionnements, pas des produits consolidés ni des emplacements. Maximum 100 lignes, pas de pagination des lignes ni de dossiers au-delà des 100 derniers.
Dossiers privés à l’opérateur du magasin ; pas encore de délégation, comptage aveugle, double approbation, pièces jointes ou export.
Pas de gel des ventes : un mouvement impose un nouveau relevé et un recomptage. Les conflits ne sont pas encore surlignés automatiquement ligne par ligne.
Le contrôle de révision renforcé concerne ce nouveau parcours. L’ancien comptage unitaire compare encore seulement les quantités.
Les champs en cours non enregistrés ne sont pas persistés ; seules les lignes validées par le bouton du formulaire le sont.
La migration ajoute une table JSON de dossier, pas un modèle normalisé de lignes ; volumes et performances à mesurer sur Android.
Les nouveaux surplus ne recalculent pas les coûts et ne créent pas de preuve d’achat. Les règles de valorisation restent à développer.
Identité de test non authentifiée, données locales non chiffrées, synchronisation inactive : ne pas utiliser en production.
La charte graphique est conservée, mais aucune conformité native ni compilation n’est certifiée.

## Recette Android à exécuter
1. Depuis Stock, filtrer un périmètre de deux approvisionnements et créer un inventaire.
2. Saisir une ligne, fermer et rouvrir l’application ; reprendre le dossier, vérifier la saisie et le stock inchangé.
3. Compléter toutes les lignes, valider avec motif et mot de confirmation ; vérifier les écarts et l’historique.
4. Rejouer la même commande par test natif : aucun double ajustement.
5. Faire un mouvement aller-retour après le relevé : validation refusée malgré un solde identique.
6. Actualiser la ligne concernée, confirmer RECOMPTER, recompter puis valider.
7. Annuler un dossier incomplet : aucune modification du stock.
8. Migrer une base v1 et une base v2 : données conservées et accès aux inventaires v3.

## Continuité
PLAN_LIVRAISON_ET_GATES.md reste applicable : application encore partielle, pas de version finale. Transferts, retours, coûts, import/export, spécificités métiers et plateforme sécurisée restent à compléter selon la baseline.
La baseline fonctionnelle v6.2 intégrale n’est pas présente dans le paquet reçu ; ne pas inventer les détails manquants.
Aucun développement en arrière-plan n’est lancé. Les fonctions décrites sont celles des sources de ce paquet.
