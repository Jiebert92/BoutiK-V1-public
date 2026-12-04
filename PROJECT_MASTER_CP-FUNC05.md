# Maître cumulatif — CP-FUNC05

## Mandat actif
Le propriétaire délègue la poursuite du développement selon les décisions existantes, sans validation à chaque micro-étape. Priorité à l’intégration des fonctions. Opaline CP-OP11 reste verrouillée ; la recette globale et les corrections graphiques sont différées. Ne pas déclarer la version finale avant preuves.

## Tranche construite
Version source Android 0.0.9-CP-FUNC05, cumulative depuis CP-FUNC04.
- Filtres de stock : tous, disponible non expiré, à décider, expiré, épuisé ; recherche par nom ou référence d’approvisionnement.
- Historique paginé par approvisionnement : mouvement signé, compartiment, solde après mouvement, motif, date, opérateur, appareil et opération. Pagination par curseur rowid, 30 lignes par page, plafond 100 ; retour aux plus récents.
- Rapports : ventes et encaissements par période UTC, sans limite aux 100 dernières factures ; encaissements regroupés par moyen, incluant les règlements ultérieurs à leur date de paiement.
- Créances actuelles toutes périodes clairement séparées des ventes/encaissements de la période. Aucun calcul de bénéfice ou fiscalité.
- Partage du rapport commercial en texte.
- Alertes vers le stock avec filtre déjà sélectionné pour quantités en attente et lots expirés.
- Les commandes transactionnelles antérieures sont inchangées ; contrôle par empreinte après retrait des seules méthodes de lecture ajoutées.
- Schémas et charte HTML inchangés. Aucun seed de démonstration ajouté à l’application ; les données des tests sont synthétiques.

## Preuves exécutées
135 tests métier/SQL Python réussis, dont 14 nouveaux exécutant les mêmes requêtes SQL que le dépôt natif.
33 contrôles de sources/outillage Python réussis. Total 168 ; ce ne sont pas des tests Android.
55 requêtes SQL littérales et 4 requêtes de lecture partagées préparées via EXPLAIN. Ressources et XML vérifiés.
44 tests instrumentés Android et 21 tests JVM fournis, NON exécutés.
Gate compilation : BLOCKED, GRADLE_9_1_0_NOT_AVAILABLE. Aucun APK, aucune conformité visuelle native validée.

## Limites de cette tranche
L’historique est par approvisionnement, pas encore une consolidation de tous les articles/fournisseurs d’un lot.
Le curseur ordonne l’insertion locale ; ce n’est pas un ordre distribué de synchronisation.
Les soldes historiques sont calculés par compartiment. Les refus sans mouvement sont dans le journal d’audit, pas dans cet historique de mouvements.
Les rapports sont des instantanés à actualiser manuellement. Dates UTC explicites, pas encore de fuseau configurable.
Les filtres expirés ne déplacent pas le stock ; ils n’implémentent ni retour fournisseur ni destruction.
Le journal et la liste des factures existants restent limités aux 100 dernières écritures. L’accueil reste fondé sur cet échantillon et n’a pas été converti en rapport exhaustif.
Les calculs de soldes historiques utilisent des sommes corrélées ; performance sur très gros volumes à tester.
Les écarts connus du dégradé et des paramètres restent ouverts.
Base locale non chiffrée, identité de test non authentifiée, synchronisation inactive : ne pas utiliser en production.

## Continuité
Lire PLAN_LIVRAISON_ET_GATES.md pour l’état des jalons, les modules absents et les prérequis du final.
Les maîtres CP-FUNC04, CP-UX02 et CP-CONST04 sont conservés comme historique. Ce document prévaut pour l’état courant.
Le HTML fonctionnel initial complet baseline v6.2 n’est pas présent dans le paquet reçu ; sa couverture intégrale ne peut pas être certifiée à partir de la seule charte.
Aucune tâche de développement en arrière-plan n’est active. Le travail réalisé est celui contenu dans ce paquet.

## Recette native à exécuter
1. Stock : filtrer disponible/en attente/expiré/épuisé, rechercher nom puis référence.
2. Ouvrir les mouvements, contrôler les soldes et parcourir plus de 30 mouvements sans doublon.
3. Rapports : créer une vente à crédit, régler un autre jour, vérifier les périodes de vente et de paiement séparément.
4. Contrôler plus de 100 ventes, une période vide et un autre magasin.
5. Vérifier dates invalides/inversées, refus de permission et partage texte.
6. Reprendre la recette CP-FUNC04 pour décisions de réception et comptage.
