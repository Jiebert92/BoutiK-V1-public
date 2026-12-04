# Maître cumulatif — CP-FUNC04

## Priorité validée par le propriétaire
Poursuivre les fonctions en suivant la charte Opaline. Reporter la correction globale des écarts de design et la recette fonctionnelle globale. Continuer les contrôles d’intégrité à chaque tranche.
La charte HTML CP-OP11 reste inchangée. Écarts connus non résolus : dégradé de la grande tuile perçu comme deux zones, paramètres différents du HTML, autres écarts à recenser en recette. Ne pas annoncer une conformité graphique.

## Sources cumulatives
Version Android 0.0.8-CP-FUNC04. Ce paquet reprend CP-UX02 et les ajouts CP-FUNC03 (non remis séparément).
- CP-FUNC03 : décision partielle ou totale sur les réceptions en attente, acceptation vers AVAILABLE, refus sorti de TO_DECIDE et documenté dans l’audit. Aucune nouvelle réception ni modification de l’original. Motif, permission receive.validate, transaction et anti-duplication.
- CP-FUNC04 : comptage unitaire du stock disponible par approvisionnement, quantité théorique et comptée, écart signé et motif, permission stock.count. Le stock en attente reste séparé. Refus si la quantité disponible a changé depuis l’ouverture. Aucun mouvement si écart nul, mais audit conservé.
- La protection du comptage compare les quantités, pas une révision : un mouvement aller-retour ramenant au même solde n’est pas détecté. Pas encore de campagne d’inventaire, gel, double validation ou valorisation des écarts.
- Un surplus sur lot expiré ne rejoint pas le stock vendable. La baisse reste possible.
- Les refus de réception sont documentés dans l’audit, pas dans un nouveau bucket REFUSED ; retour fournisseur et remboursement restent à développer.

## Contrôles de cette tranche
121 tests métier Python/SQLite réussis (16 nouveaux de décision et 15 nouveaux de comptage depuis CP-UX02).
29 contrôles Python de sources/outillage réussis. Total 150 ; aucun n’est un test Android exécuté.
55 requêtes SQL natives préparées, XML et ressources vérifiés. Schémas inchangés.
39 tests instrumentés Android et 15 tests JVM fournis, non exécutés.
Compilation bloquée avant exécution : GRADLE_9_1_0_NOT_AVAILABLE. Aucun APK.
Le gate native exige Gradle 9.1.0 finale et SDK 36. Wrapper incomplet conservé : installation Gradle requise.

## Continuité
Les documents antérieurs sont conservés : PROJECT_MASTER_CP-UX02.md et PROJECT_MASTER_CP-CONST04.md. Leur état technique est historique ; ce fichier prévaut pour la tranche courante.
Les écrans et composants Opaline, recherches, ventes, factures, clients, règlements et caisse de CP-UX02 sont conservés.
Base locale non chiffrée, identité de test non authentifiée, synchronisation inactive. Ne pas utiliser en production.
La baseline fonctionnelle initiale complète n’est pas reconstituée ; conserver les documents maîtres antérieurs.

## Parcours de recette à exécuter sur Android
1. Créer un produit et un approvisionnement ; recevoir 10 unités dont 8 acceptées et 2 en attente.
2. Traiter 1 unité en attente : acceptation. Disponible 9, en attente 1. Vérifier le journal.
3. Compter 7 unités disponibles, motif obligatoire : disponible 7, en attente toujours 1.
4. Rejouer la même commande par test natif : aucun double ajustement.
5. Ouvrir un comptage puis modifier le stock par une autre opération : le comptage ancien doit être refusé.
6. Vérifier zéro compté, annulation, erreur de saisie, fermeture et réouverture.

## Suite proposée, non encore construite
Historique détaillé des mouvements par lot et filtres de stock ; puis campagnes d’inventaire et autres modules selon le registre de référence. Les fonctionnalités non présentes ne doivent pas être considérées comme terminées.
