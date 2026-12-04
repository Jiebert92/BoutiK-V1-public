# Maître cumulatif CP-FUNC09

## Mandat et décisions conservées
Poursuite fonctionnelle cumulative depuis CP-FUNC08. Charte Opaline CP-OP11 verrouillée. Retouches globales du dégradé et des paramètres différées, non certifiées conformes. Aucun élargissement aux fonctions fiscales.
Version source Android : 0.0.13-CP-FUNC09. Schéma SQLite v3 inchangé.

## Ajouts de cette tranche
- Factures : recherche littérale par référence de facture ou de vente, période de vente UTC, filtres toutes / à régler / soldées.
- Journal : recherche par événement, entité, opération, motif ou opérateur et période UTC.
- Pagination descendante par curseur, 30 résultats par écran, accès aux éléments au-delà des 100 derniers, retour aux plus récents.
- Critères réellement appliqués affichés avec les résultats. Changer les champs ne change pas silencieusement les résultats chargés.
- Facture originale conservée. Payé et reste courant calculés séparément dans une transaction de lecture.
- Permissions sale.read et audit.read contrôlées dans le dépôt ; magasin courant imposé aux requêtes.
- Requêtes paramétrées, recherche limitée à 200 caractères, pages bornées, dates et ordre des bornes validés.
- Consultation et partage de facture conservés. Aucun changement des commandes de vente, paiement, caisse ou inventaire.

## Acquis précédents conservés
Inventaire par dossier : relevé initial, saisie, récapitulatif des écarts et blocages, annulation et clôture transactionnelle avec revérification des mouvements. Le récapitulatif ne réserve ni ne gèle le stock. Pas de total de quantités hétérogènes ni de valorisation ajoutée.
Les maîtres précédents sont conservés dans le paquet comme historique ; ce fichier prévaut pour l'état courant.

## Contrôles exécutés
216 tests métier/SQL Python réussis, dont 20 nouveaux sur les requêtes de consultation. 37 contrôles de sources réussis, dont 4 nouveaux. Données de test synthétiques uniquement, aucune fixture injectée dans l'application.
Contrôle statique global terminé : ressources XML, références de ressources, préparation de 65 instructions SQL natives, 4 requêtes de lecture et 2 requêtes de consultation. Ce contrôle ne compile pas Kotlin.
4 tests instrumentés Android ajoutés ; non exécutés. 62 tests instrumentés et 22 tests unitaires natifs fournis au total, non exécutés ici.
Gate de livraison natif : bloqué, Gradle absent du PATH. Aucun APK produit, aucune compilation Android ni recette visuelle native validée.
Les journaux exécutés sont dans evidence/CP-FUNC09/. Les preuves des tranches antérieures sont historiques.

## Limites courantes
- Pages consultées sur demande, pas de mise à jour temps réel. Les soldes et filtres de règlement peuvent évoluer entre deux chargements. Relancer la recherche pour actualiser.
- Recherche insensible à la casse ASCII SQLite ; pas de normalisation complète des accents.
- Ordre de pagination : ordre local d'insertion, pas un classement chronologique garanti en cas d'import futur.
- Périodes UTC inclusives ; pas de conversion au fuseau local dans cette tranche.
- Pagination ajoutée aux écrans Factures et Journal seulement. Les autres listes restent soumises à leurs limites existantes.
- Inventaire limité à 100 approvisionnements disponibles, hors attente/quarantaine. Dossiers privés à l'opérateur du magasin ; pas de délégation ni double approbation.
- Sur un inventaire clôturé, les champs de stock courant ne constituent pas une photographie historique de clôture.
- Données locales non chiffrées, identité de test, synchronisation inactive : ne pas utiliser en production.

## Recette native restant à exécuter
Compiler et exécuter les tests natifs. Créer plus de 100 factures et événements, parcourir toutes les pages et vérifier absence de doublons. Vérifier recherche, périodes, caractères spéciaux, soldes partiels et permissions. Vérifier smartphone/tablette, clavier et défilement, puis rejouer les parcours vente/caisse/inventaire.

## Fichiers et reprise
ZIP : sources cumulatives, tests et preuves. HTML : enveloppe de téléchargement contenant le même ZIP, pas une application ni un APK. MD : point de reprise courant.
Les transferts et les autres modules du plan restent à développer. Cette tranche n'achève pas l'application. Baseline fonctionnelle initiale intégrale absente du paquet reçu. Aucun travail en arrière-plan.
