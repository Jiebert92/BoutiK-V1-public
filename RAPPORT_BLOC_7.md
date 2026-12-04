# Bloc 7 : particularités métier

## Livraison cumulative 0.0.24-BLOC07
Sources Android cumulatives, versionCode 24, base commerciale chiffrée v8. La compilation, les tests instrumentés et la recette visuelle Android restent non exécutés, conformément à l’autorisation de livraison sans validation native. Aucun APK fourni.

## Intégration par métier
- Bar & Restaurant : tables et zones, séances avec ou sans plan, personnes et serveur, commandes bar/cuisine, préparation/prêt/servi, consommation du stock au service, règlement ultérieur sans deuxième sortie, sélection de lignes et payeurs distincts, déplacements et clôture avec conservation de l’historique. Recettes, production de portions avec consommation FEFO, portions offertes et bilan des quantités. Emballages pleins/vides/casiers et consignes distinctes de la vente.
- Quincaillerie : découpe et sous-lot d’origine, conservation du coût unitaire connu, chute à statuer sans perte automatique, pas de vente et reliquats signalés. Observation de rendement issue d’un comptage validé ; proposition et application du coefficient séparées, sans recalcul des saisies historiques. Conditionnements et conversions hérités du Bloc 3 conservés.
- Mode & Shopping : variantes réellement approvisionnées, attributs existants, variante épuisée conservée, collection/matière/coupe/référence/code-barres et photos locales. Les variantes et catégories restent gérées par le catalogue commun.
- Téléphonie & High-Tech : unité physique détachée du stock existant, IMEI/série/BOTH/N/A explicite, unicité, état commercial et physique, prix propre soumis au droit catalogue, garantie et identité figées dans la facture. Vente/réservation/retour d’une unité entière. Packs composés : disponibilité calculée sur composants et vente sans stock fictif de pack. Identité et photos conservées lors des transferts locaux.
- Alimentation & Supérette : batch fabricant distinct du lot d’approvisionnement, date connue ou contrôle physique ou N/A, sous-lots sans prolongation de date, contrôles groupés et isolement à statuer. Priorité FEFO contrôlée dans la vente et l’allocation des commandes ; aucun rebut automatique.

## Présentation et protection
Composants Opaline existants réutilisés, onglets métier, listes paginées, formulaires par groupes de quatre champs et aides dépliables. Photos importées par le sélecteur natif, normalisées et conservées dans la base chiffrée ; pas de chargement distant. État de travail purgé au verrouillage. Mutations protégées par session, permission, transaction et journal.

## Vérifications exécutées
- 415 contrôles d’outillage réussis sur une exécution segmentée documentée, puis 38 contrôles d’intégration réussis après les deux derniers renforcements de permissions. Bilan : 417 contrôles distincts réussis, sans additionner les répétitions.
- 36 scénarios du noyau Java de production exécutés sur JVM, inclus dans un test d’outillage et non ajoutés au total.
- Migrations chiffrées v1 à v7 vers v8 testées sous Linux.
- 50 fichiers Kotlin analysés grammaticalement sans erreur. Ce contrôle ne valide pas les types, les dépendances Compose ni l’exécution Android.
- 16 nouveaux scénarios Android fournis, non exécutés.
- Le premier passage général conserve deux échecs initiaux : nom de fonction Kotlin réservé dans un test, corrigé ; empreinte de protection de la vente modifiée intentionnellement, revue explicitement. Les tests ne sont pas supprimés. Le passage général suivant a atteint la limite de durée ; sa reprise segmentée couvre tous les tests restants. Voir verification/bloc7_segmented_passes.json, bloc7_segment_*.txt et bloc7_final_permissions.txt.

## Réserves explicites
Cette remise contient les parcours métier en sources ; elle ne certifie pas un produit prêt à la production. La recette native reste obligatoire avant utilisation réelle.
- Le plan de salle est une grille simple par zone, pas un éditeur libre avec glisser-déposer ; quatre colonnes et trois rangées par zone.
- Les pièces/portions commandées sont individualisées jusqu’à 100 unités pour les règlements séparés ; une quantité fractionnaire ou supérieure reste une ligne entière à régler.
- Les paiements opérateur sont constatés manuellement, sans intégration bancaire ou Mobile Money.
- La calibration de rendement exige une attribution explicite de la cause ; elle ne prouve pas automatiquement qu’un écart d’inventaire provient de la conversion.
- Les photos sont limitées à huit par produit/unité, import source 8 Mo, image normalisée 2 Mo maximum. Pas de prise de photo intégrée ni de scanner matériel certifié.
- La garantie est une information figée sur la vente ; aucun portail constructeur ou processus complet de SAV n’est annoncé.
- Les données restent locales. Synchronisation, sauvegarde applicative et exploitation finale restent aux blocs prévus.
- Les projections métier chargent les dossiers locaux avant pagination d’affichage ; performances à qualifier sur un gros historique.
- Les réserves de valorisation et de validation native des blocs précédents restent ouvertes.

## Installation et reprise
Ouvrir android-client dans l’environnement Android. Conserver applicationId et signature de l’installation existante ; ne pas désinstaller pour contourner une erreur. Tester la migration v7 vers v8 avec des données non irremplaçables. Un ancien APK ne doit pas ouvrir une base v8.

Prochain périmètre : Bloc 8, pilotage, alertes et échanges. Aucun développement du Bloc 8 n’est inclus.
