# Opaline · Rapport de livraison du Bloc 3

**Version des sources : 0.0.20-BLOC03**  
**Date : 21 novembre 2026**  
**Objet : catalogue, conditionnements, fournisseurs, achats et réceptions.**

## 1. Statut de cette remise

Le Bloc 3 est intégré au projet cumulatif sous forme de sources. Ce n’est plus un schéma préparatoire isolé : les commandes, la migration et les parcours sont raccordés à l’application. La livraison suit l’autorisation de poursuivre sans installer ni télécharger un environnement de compilation Android ici.

**Aucune compilation Android, aucun APK, aucune exécution des tests instrumentés et aucune recette visuelle sur appareil ne sont annoncés comme réussis.** La clôture de la validation native reste ouverte. Cette remise n’est pas une version de production et ne vaut pas acceptation utilisateur.

## 2. Fonctions intégrées

### Catalogue
- Catégories et sous-catégories par relation parent/enfant, avec refus des cycles et des rattachements intermagasins.
- Fiche produit, unité de base, prix de vente par défaut ; catégorie, marque, modèle et segment facultatifs.
- Recherche des articles et des appellations locales, listes et sélecteurs paginés à cinq résultats.
- Prix spécifique d’un article ou d’une variante ; champ vide pour revenir au prix hérité.
- Archivage et réactivation sans suppression des historiques ni des quantités existantes.
- Refus de la recréation accidentelle d’une fiche produit de même identité.

### Variantes réelles
- Attributs explicites, sans génération automatique du produit cartésien des tailles/couleurs.
- La nouvelle variante reste un brouillon jusqu’à son premier approvisionnement. Sa création et cet achat sont enregistrés dans la même transaction. Une annulation ou un achat rejeté ne laisse pas de variante fictive.
- Une variante déjà approvisionnée reste présente quand son stock est épuisé.
- L’éditeur commun expose deux dimensions facultativement combinées ; le moteur accepte davantage d’attributs. La matrice spécialisée Mode & Shopping et les enrichissements photo/code-barres ne sont pas présentés comme livrés dans ce bloc commun.
- Pour le premier achat d’une nouvelle variante, le parcours commun utilise son unité de base. Les conditionnements supplémentaires peuvent ensuite être ajoutés à sa fiche.

### Formats, conditionnements et conversions
- Plusieurs conditionnements pour le même article : pièce, carton, palette, rouleau, vrac ou autre libellé métier.
- Équivalence rationnelle exacte : par exemple 12 unités pour 1 carton, ou 983 mètres pour 10 rouleaux après constat réel.
- Distinction entre équivalence déterministe, estimation et rendement observé.
- Une estimation ne devient jamais silencieusement une quantité de stock exacte. Le rendement doit être vérifié avant validation.
- Refus des dimensions incompatibles, des quantités invalides, des dépassements et des conversions nécessitant un arrondi non autorisé.
- Plusieurs composants de saisie sur une ligne : par exemple 2 palettes + 3 cartons. Le parcours permet jusqu’à 50 composants, affichés progressivement.
- Chaque achat conserve les quantités et libellés saisis, ainsi que l’équivalence et la révision utilisées. Modifier un carton pour les prochains achats ne recalcule pas les anciens.

### Fournisseurs et lots
- Répertoire fournisseur par magasin : nom, téléphone, adresse, note, archivage et réactivation.
- Historique des achats rattachés au fournisseur identifié.
- Rattachement volontaire d’un ancien achat à une fiche fournisseur, sans fusion automatique des noms libres ni réécriture du nom d’origine.
- Lot logique multiarticles et multifournisseurs, filtre par lot, nom et note modifiables avec motif.
- Un même lot peut regrouper achats directs et commandes suivies. Les modes historiques inconnus restent inconnus.
- Une validation crée une ligne d’achat ; les lignes suivantes peuvent rejoindre le même lot. Il ne s’agit pas d’un panier multiarticles validé en une seule fois.

### Achats et réceptions
- Deux parcours : commander puis réceptionner, ou acheter et réceptionner dans la même opération.
- Sélection de l’article, du fournisseur, du lot et de la référence du document fournisseur ; saisie native, montant d’achat connu et expiration facultative.
- Le montant d’achat est conservé séparément du prix de vente. Un montant non renseigné reste inconnu, il n’est pas transformé en coût nul.
- Réceptions partielles, avec distinction commandé / reçu / accepté / refusé / à décider.
- Reçu = accepté + refusé + à décider ; refus de la surréception.
- Seule la quantité acceptée rejoint le stock disponible. Les quantités à décider restent hors vente ; leur décision ultérieure est tracée.
- Refus d’accepter un article déjà expiré dans le stock vendable.
- Le profil autorisé uniquement à réceptionner peut consulter ses réceptions sans obtenir le répertoire des contacts fournisseurs ni le droit d’acheter.

## 3. Données et architecture

### Migration additive vers CommerceDb version 4
Les versions commerciales 1, 2 et 3 sont prises en charge. La migration ajoute le catalogue sans effacer produits, approvisionnements, ventes, factures, mouvements ou audits.

Pour les anciennes données :
- le SKU existant est conservé ;
- une famille simple est rattachée au magasin dont l’origine est prouvée par les approvisionnements ou l’audit ;
- aucune variante, marque, catégorie, identité fournisseur ou équivalence de carton/rouleau n’est inventée ;
- seule l’identité certaine « 1 unité de base = 1 unité de base » est ajoutée comme conditionnement utilisable ;
- les quantités natives et libellés d’origine restent inchangés ;
- un produit sans origine magasin démontrable n’est pas arbitrairement affecté.

### Invariants
Les mutations réutilisent le dépôt de session, les permissions, la transaction, l’idempotence et l’audit existants. L’achat direct et sa réception partagent la même transaction. Les identités et les instantanés natifs sont protégés par contraintes et déclencheurs SQL. L’unité de base d’un produit existant n’est pas réécrite.

Les prix effectifs sont projetés par magasin. Un ancien SKU partagé ne doit pas voir son prix écrasé par la modification d’un autre magasin. Les factures déjà enregistrées ne sont pas recalculées.

Les formulaires et le brouillon d’achat appartiennent à l’espace de session conservé par le ViewModel. Ils sont effacés au verrouillage ou à la fermeture de session. Les entrées sont copiées avant passage au travailleur. Une commande réussie suivie d’un problème d’affichage ne doit pas être rejouée comme un nouvel achat.

## 4. Contrôles effectivement exécutés

**184 tests distincts réussis, aucun échec et aucun test ignoré dans les groupes terminés.**

- 136 tests de non-régression du socle existant.
- 48 tests de catalogue : contraintes SQLite, raccordement des sources, politique Java de production exécutée sur JVM et migrations SQLCipher sous Linux.
- Contrôles complémentaires des dernières modifications, sans les recompter comme de nouveaux tests distincts.
- Migrations chiffrées 1 → 4, 2 → 4 et 3 → 4, intégrité, clés étrangères et conservation des anciennes lignes ; création neuve du schéma 4.
- Analyse grammaticale des 38 fichiers Kotlin : aucune erreur signalée. **Ce contrôle n’est pas une compilation Kotlin.**
- Vérification statique des paramètres de 119 appels SQL littéraux : aucune incohérence signalée.
- Réutilisation exacte des composants graphiques verrouillés disponibles, documentée par empreintes. **Cela ne remplace pas la recette visuelle des nouveaux écrans.**

La première exécution globale a dépassé son budget de temps. Les tests ont ensuite été exécutés en deux groupes disjoints terminés, puis les sources modifiées ont fait l’objet de contrôles ciblés. Les journaux sont conservés dans `evidence/BLOC03/`.

**27 nouveaux tests instrumentés du dépôt catalogue sont fournis, non exécutés ici.** Le projet contient 128 tests instrumentés au total. Ne pas additionner ces tests fournis aux 184 contrôles exécutés.

Trois anciennes commandes ont été intentionnellement étendues : `addProduct`, `addSupply`, `receive`. Leur évolution est décrite et empreintée. Les tests historiques n’ont pas été supprimés ; les autres commandes restent protégées par leurs références antérieures.

## 5. Limites et frontières maintenues

- Pas d’APK ni de preuve de compilation Android pour ces sources.
- Recette appareil, rotation réelle, clavier, accessibilité, performances et comparaison visuelle des nouveaux parcours à réaliser.
- Pagination de présentation ; les données du catalogue du magasin sont encore chargées ensemble sur le travailleur. Les très gros volumes ne sont pas qualifiés.
- Pas de synchronisation distante ni de sauvegarde/restauration opérationnelle ajoutée par ce bloc.
- Pas de compte courant fournisseur complet, d’avances, de paiements fournisseurs ou de solde calculé artificiellement.
- Pas de coût de revient complet, ventilation des frais ou valorisation des reliquats annoncés comme achevés : c’est la suite du travail sur les coûts.
- Pas d’import Excel opérationnel, de catalogue de démarrage exhaustif, de matrice métier avancée ou de pièces jointes fournisseur annoncés comme livrés ici. La référence du document est enregistrée, pas le fichier numérisé.
- Les fonctionnalités spécialisées des cinq métiers restent dans leurs blocs prévus. La charte graphique n’est pas rouverte.

## 6. Contenu du paquet

- `android-client/` : projet Android cumulatif, sources Kotlin/Java, schémas actifs et tests.
- `references/` : références fonctionnelles et graphiques conservées.
- `evidence/BLOC03/` : résultats, contrôles et empreintes des évolutions.
- `RECETTE_BLOC_3.md` : scénarios à exécuter sur l’application compilée.
- `PROJECT_MASTER_BLOC_3.md` : point de contrôle cumulatif et décisions de continuité.
- `MANIFEST_SHA256_BLOC_3.txt` : empreintes des fichiers du projet.

Ouvrir le dossier `android-client` dans l’environnement Android prévu. Le wrapper et les prérequis historiques restent documentés ; aucune distribution Gradle ni aucun SDK n’ont été téléchargés dans cette remise.

## 7. Point de reprise

Le prochain bloc fonctionnel est le **Bloc 4 : coûts d’approvisionnement, répartition des frais et coût de revient**, en s’appuyant sur les lots, fournisseurs et quantités natives désormais raccordés. La validation native et la recette des blocs livrés restent explicitement à effectuer, sans renommer ces absences en réussites.
