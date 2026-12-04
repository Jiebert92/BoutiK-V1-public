# Maître cumulatif — CP-FUNC06

## Mandat et référence
Poursuivre les fonctions sans rouvrir les décisions validées. Charte Opaline CP-OP11 inchangée. Corrections globales du dégradé et des paramètres différées selon la consigne du propriétaire.
Ce point de reprise prévaut pour l’état courant ; les maîtres précédents sont conservés comme historique.

## Tranche intégrée aux sources
Version Android 0.0.10-CP-FUNC06, cumulative depuis CP-FUNC05.
- Mise en quarantaine de tout ou partie du stock disponible par approvisionnement.
- Libération partielle ou totale après contrôle, avec permission distincte stock.release.
- Motif obligatoire, deux mouvements compensés dans une transaction, journal avant/après, idempotence.
- Quantités isolées retirées du stock disponible : les ventes ne consomment que AVAILABLE.
- Refus de libérer un lot expiré ; l’isolation d’un lot expiré reste possible.
- Affichage de la quantité isolée dans Stock, filtre Quarantaine, alerte ouvrant ce filtre.
- Le filtre Épuisé ne classe plus comme vide un approvisionnement ayant du stock en quarantaine.
- Historique des mouvements existant compatible avec le compartiment QUARANTINE.
- Aucun changement des schémas SQL, aucune migration destructrice et aucune nouvelle image.
- Les commandes antérieures restent identiques après retrait de la nouvelle méthode et des ajouts explicites de lecture du stock ; contrôle de régression par empreinte conservé.

## Vérifications réellement exécutées
153 tests métier/SQL Python réussis, dont 18 nouveaux sur quarantaine/libération.
33 contrôles Python de sources et d’outillage réussis. Total : 186, pas des tests Android.
57 requêtes SQL littérales et 4 requêtes de lecture partagées préparées via EXPLAIN. Ressources et XML contrôlés.
48 tests instrumentés Android et 22 tests JVM fournis, NON exécutés. Cette tranche ajoute 4 tests instrumentés et 1 test JVM.
Compilation bloquée avant exécution : GRADLE_9_1_0_NOT_AVAILABLE. Aucun APK produit, aucune conformité graphique native validée.
Les données utilisées dans les tests sont synthétiques ; aucune donnée de démonstration injectée dans l’application.

## Limites et distinction des états
QUARANTINE est un stock physiquement isolé, non une perte, un retour fournisseur ou une destruction.
TO_DECIDE reste réservé au parcours existant de quantités en attente ; cette tranche ne déplace pas ces quantités.
L’ancienne méthode hold du banc Python reste historique et déplace vers TO_DECIDE ; la nouvelle méthode quarantine_stock et son équivalent natif sont explicites et distincts.
Les permissions sont vérifiées dans le dépôt natif. L’identité de test possède les permissions ; aucun gestionnaire de rôles ni authentification de production n’est ajouté ici.
Le formulaire reste générique Opaline ; il n’y a pas de double approbation ni pièce jointe de contrôle.
Le comptage existant porte uniquement sur AVAILABLE. Il faut exclure physiquement la quarantaine du comptage ; un surplus déclaré à tort peut encore contourner cette séparation. Campagnes d’inventaire et validations renforcées restent à développer.
La libération utilise la date locale de l’appareil ; pas encore de temps de confiance ni de synchronisation.
Les filtres d’accueil et les indicateurs globaux ne sont pas tous adaptés aux nouveaux compartiments. La vue Stock et les alertes sont les points d’entrée de cette tranche.
Base locale non chiffrée, identité non authentifiée, synchronisation inactive : ne pas utiliser en production.

## Recette Android à exécuter
1. Réceptionner 10 unités acceptées ; isoler 3 : disponible 7, quarantaine 3.
2. Libérer 1 après contrôle : disponible 8, quarantaine 2. Vérifier les deux mouvements et le journal.
3. Rejouer la même opération : aucun doublon. Dépasser le solde source : refus sans écriture partielle.
4. Tenter une libération sans stock.release : refus. Tenter de libérer un lot expiré : refus.
5. Vérifier filtre, alerte, reprise après fermeture et impossibilité de vendre la quantité isolée.
6. Reprendre les recettes CP-FUNC04 et CP-FUNC05 pour comptage, décisions de réception, historique et rapports.

## Suite et jalons
Le plan PLAN_LIVRAISON_ET_GATES.md reste applicable : modules encore partiels, compilation et recette natives non franchies, sécurité et application Administrateur non terminées.
La baseline fonctionnelle v6.2 intégrale n’est pas incluse dans les sources reçues ; ne pas prétendre certifier toute sa couverture à partir de la seule charte.
Prochaine dépendance identifiée : inventaires multi-lignes persistants et contrôle de révision, puis transferts et autres modules selon les spécifications disponibles. Aucun de ces modules n’est déclaré terminé par ce paquet.
Aucun développement en arrière-plan n’est lancé.
