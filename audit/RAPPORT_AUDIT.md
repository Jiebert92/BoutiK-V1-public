# Rapport de reprise CP-AUDIT01

**Date :** 21 novembre 2026  
**Version source :** 0.0.14-CP-AUDIT01  
**Verdict : PHASE NON CLÔTURÉE. Sources corrigées partiellement, pas une application complète validée.**

## 1. Résultat essentiel
Le livrable CP-FUNC09 est un prototype Android natif partiel. Les mécanismes de vente, facture, caisse, comptes clients, mouvements, réception, quarantaine et inventaires existent réellement dans les sources. Leur présence et les tests Python ne prouvent ni leur compilation Kotlin ni leur fonctionnement sur appareil.
La remise en conformité graphique intégrale demandée n’est pas achevée. Plusieurs écrans restent structurellement différents du HTML. Aucun APK n’a été produit. Il serait incorrect de présenter cette archive comme le livrable final fonctionnel demandé.

## 2. Références et arbitrages
- Cahier des charges : les dix documents extraits de la baseline active v6.2, conservés dans references/baseline-v6.2. Empreintes du manifeste vérifiées ; registres JSON et CSV contiennent 69 décisions.
- Charte officielle : design/Opaline_6_Apparences_CP-OP11.html. Empreinte SHA-256 ff953c4be409074068d2eac5b52f0100ecbfc23feb86d6ef93f8b8761e44820a, identique au fichier fourni.
- État reçu : archive CP-FUNC09, sources Kotlin, schémas, requêtes partagées, tests et points de contrôle CP-FUNC04 à 09 examinés.
- La baseline indique encore que le choix UX est ouvert ; la mission actuelle, plus récente et explicite, impose CP-OP11. Cette consigne prévaut sans modifier les sources historiques.
- Le titre interne du HTML mentionne CP-OP08 alors que le nom et les dernières règles CSS sont CP-OP11. La référence est le fichier exact fourni, pas le titre ancien.
- Les paramètres du HTML sont eux-mêmes un prototype simplifié à quatre cartes. Rétablir ces cartes ne développe pas la sauvegarde, les licences ou le mode Expert.
- Les chiffres et exemples du HTML sont fictifs : ils ne sont pas injectés dans l’application pour imiter visuellement une activité réelle.

## 3. Vérifications réellement effectuées
- Extraction des deux ZIP ; contrôle des chemins avant extraction.
- Lecture des références fonctionnelles et des règles CSS/JavaScript de la maquette.
- Navigation automatisée du HTML dans Chromium : 10 destinations, smartphone, tablette portrait et paysage, soit 30 captures de référence. Ces captures ne sont PAS des captures de la nouvelle application.
- Examen de MainActivity.kt, LocalCommerce.kt, CommerceDomain.kt, composants, dialogues, palettes, filtres et schémas.
- 216 tests métier/SQL Python réussis sur l’état reçu. L’adaptateur métier et les 13 fichiers protégés SQL/domaine/requêtes restent identiques après correction, vérification SHA-256.
- 46 contrôles Python de sources/outillage réussis après modifications, dont 9 nouveaux. Deux anciennes assertions ont été corrigées pour suivre la référence réelle : photo 48 % au lieu de 52 %, dialogue 490 dp au lieu de 560 dp. Aucun test métier n’a été retiré.
- Préparation de 65 instructions SQL littérales, 4 requêtes de lecture et 2 requêtes de consultation ; XML et références de ressources contrôlés.
- 64 tests instrumentés Android et 27 tests unitaires natifs fournis, NON exécutés.
- Gate natif bloqué avant compilation : Gradle 9.1.0 absent ; SDK Android 36 et adb non disponibles dans l’environnement. Aucun APK, aucun lint Android exécuté, aucune migration native exécutée.
- La tentative de validation globale initiale a été interrompue par délai limite. Le rapport statique livré provient de la portion statique exécutée séparément ; le journal des 216 tests réussis est conservé séparément. Aucune réussite globale n’est inventée.

## 4. Corrections apportées aux sources
### Visuel
1. Grande tuile : photo à 48 % de largeur, opacité 0,76, masque alpha progressif transparent vers opaque à 34 % de la photo, isolé dans une couche de composition. Le voile de couleur conserve ses arrêts 0/36/65/100 %. La coupure rectangulaire n’est plus imposée par une photo sans masque. Le rendu doit encore être confirmé sur Android.
2. Cartes communes : arrondi 28 dp, padding 21 dp, mélange de surface et de teinte douce, liseré dérivé du thème. Le mélange des canaux sRGB suit la règle CSS 48 % en clair / 55 % en sombre.
3. Navigation tablette : suppression de l’icône décorative supplémentaire en tête du rail ; libellés sous les icônes et rail plein côté gauche conservés. Hauteur de barre supérieure rapprochée du HTML.
4. Accueil tablette intermédiaire : grande tuile au-dessus de quatre indicateurs, puis actions ; l’accueil n’est plus systématiquement une composition paysage comprimée. Les contraintes de largeur du shell sont propagées à l’accueil et aux réglages.
5. Réglages : composant dédié ; quatre sections officielles, une colonne en compact/intermédiaire et deux à partir de 900 dp. Les préférences d’apparence existantes restent disponibles dans une carte distincte et continuent d’utiliser les mêmes clés de préférences.
6. Dialogues : surface unifiée, largeur maximale 490 dp, suppression du bandeau/pied colorés ajoutés auparavant, titre et fermeture conservés, actions empilées pour limiter les débordements. L’icône passée par les appelants est conservée dans la signature mais n’est plus affichée dans le bandeau supprimé.

### Technique et cohérence
7. Vente : le catalogue proposé exclut désormais les lots expirés, comme le filtre Disponible. Le dépôt refusait déjà leur vente ; l’interface ne les propose plus inutilement.
8. Comptage zéro : même limite de longueur et même refus de notation scientifique que le parseur de quantité positive. Cinq tests JVM supplémentaires fournis, non exécutés.
9. Réglages : suppression du texte caduc affirmant que les campagnes d’inventaire sont indisponibles.
10. Gate de livraison : correction du chemin de lecture des preuves natives, qui pointait vers CP-FUNC09/native alors que le runner et la CI écrivent evidence/native. Les contrôles de complétude, sécurité et acceptation visuelle restent faux tant qu’ils ne sont pas établis.
11. Aucun changement de schéma SQLite v3, identifiant d’application, nom de base, commandes de vente/paiement/caisse/inventaire ou données existantes. Aucune fonctionnalité métier nouvelle.

## 5. État fonctionnel constaté
### Présent, mais non validé sur Android
Vente avec prix unitaire négocié, facture interne anonyme ou identifiée, brouillon, paiement manuel espèces/Mobile Money/carte, caisse, crédit limité, règlements et relevé client, réceptions partitionnées, décisions d’attente, quarantaine, comptages, dossiers d’inventaire, recherches/pagination factures et journal, rapports simples.
### Partiel ou différent du besoin
Catalogue plat, approvisionnements sans coûts d’achat, fournisseur textuel, un magasin local, identité de test dotée de toutes les permissions, alertes calculées sans cycle persistant, rapports texte, inventaire limité au disponible et à 100 lignes, accueil fondé sur les 100 factures récentes.
### Non développé dans le code examiné
Comptes fournisseurs complets, réservations, transferts/sous-lots, retours et avoirs, moteur de coûts CD1/K/CC2, valorisation CMP/FIFO, variantes complètes, unités sérialisées/garanties, cuisine/tables/séances, conversions/reliquats avancés, import/export structuré, sauvegarde chiffrée/restauration, authentification de production, licences et application Administrateur, synchronisation/outbox.
Le choix d’un métier modifie l’image et le libellé, pas l’existence de son moteur métier.

## 6. Écarts graphiques qui subsistent
- Vente : liste au lieu de grille et absence de panier permanent tablette.
- Stock : écran très long regroupant catalogue, approvisionnements, réceptions et inventaire ; pas de liste-détail dédiée.
- Achats : simple renvoi vers Stock, pas l’organisation de la maquette.
- Comptes : pas de vue fournisseurs ni de composition tablette équivalente.
- Rapports : pas de composition ni de moteur de coûts équivalents.
- Alertes : pas de cycle de traitement ni de présentation complète.
- Plus : menu modal au lieu de page de destinations ; Mon métier absent.
- Accueil : indicateurs et organisation activité/priorités encore différents ; données réelles limitées explicitement distinguées des exemples.
- Tous écrans : typographie, grands textes, contrastes, clavier, rotation, fenêtres partagées, focus, accessibilité et captures comparatives natives non validés.
Voir audit/INVENTAIRE_ECRANS.md pour la revue de chaque destination et famille de dialogues.

## 7. Risques et limites
La base n’est pas chiffrée ; l’identité n’est pas authentifiée ; les droits ne sont pas administrables. Ne pas utiliser avec des données commerciales réelles. Le module Android unique et la très grande activité ne satisfont pas encore la cible ViewModel/état immutable/couches indépendantes. Les chaînes françaises restent en dur. Les migrations v1/v2 vers v3 sont écrites mais non exécutées sur Android.
Le comptage unitaire compare encore seulement les quantités ; un aller-retour au même solde peut échapper à ce contrôle. Les dossiers d’inventaire utilisent une révision des mouvements et sont mieux protégés.
Les corrections de sources ne prouvent pas l’absence de régression visuelle ou fonctionnelle. Les 216 tests Python concernent le banc Python/SQLite, pas l’adaptateur Android en exécution.

## 8. Ordre de travail restant, sans exécution de phase suivante
### Finir la présente phase
1. Disposer de Gradle 9.1.0, JDK 17, SDK 36 et d’un émulateur/appareil ; compiler, exécuter les tests JVM, lint, migrations et tests instrumentés.
2. Corriger les erreurs natives éventuelles sans élargir le périmètre.
3. Terminer la reprise structurelle de chaque écran listé en section 6.
4. Produire les captures Android comparatives dans les trois formats, les six thèmes et les deux modes, avec états vides/erreurs/clavier/grands textes.
5. Rejouer vente, facture, caisse, règlement, réception, quarantaine et inventaire ; vérifier la conservation des données.
6. Remettre APK et sources complètes, rapport final et demander la validation du propriétaire.
### Après validation explicite seulement
Reprendre le backlog fonctionnel selon la baseline : socle sécurisé et organisation, catalogue/achats/coûts/stock, comptes/rapports/métiers, sauvegarde/licences/Administrateur, synchronisation après prototypes. Cette liste est un ordre de dépendances, pas une autorisation de commencer.

## 9. Point d’arrêt
Aucune phase fonctionnelle suivante n’a été engagée. Ce checkpoint est une remise intermédiaire bloquée, pas la clôture de la première phase demandée. L’autorisation de poursuivre les nouvelles fonctionnalités n’est ni demandée ni présumée à ce stade.
