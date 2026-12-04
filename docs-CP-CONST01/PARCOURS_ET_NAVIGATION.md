# CP-CONST01 · Parcours opérationnels et navigation
Date : 20 novembre 2026. Statut : spécification de construction, pas recette finale.

## Références et priorité
Le HTML initial et sa baseline v6.2 restent la boussole fonctionnelle. Lecture de reprise : PROJECT_MASTER_CONTINUITE_CP-D1-05.md, MATRICE_DECISIONS_CP-A01.md et AUDIT_REPRISE_CP-A01.md. Le registre actif prévaut sur les formulations plus anciennes du maître. Exemple important : CAT-001 impose en interface Catégorie → Produit → Variante → Unité sérialisée facultative ; le modèle n’est pas un niveau obligatoire.
La présente tranche ne remplace ni les archives initiales ni le registre normatif. Les sources historiques ne sont pas réécrites. La validation graphique explicite du 20 novembre remplace uniquement les anciens statuts « direction UX non validée ».

## 1. Charte immuable, contenu évolutif
Référence graphique : Opaline CP-OP11, conservée octet pour octet dans design/. Six apparences et clair/sombre, pictogrammes remplis, liserés thématiques, raccourcis circulaires, rail tablette gauche pleine hauteur compact avec libellés sous les icônes et espacement modéré. Ne pas réintroduire le voile gauche abandonné. Ne pas déplacer ou redessiner ces composants pour ajouter un module.
Les nouvelles pages utilisent ces composants ; les nouveaux parcours n’autorisent pas une refonte. Les images métier restent illustratives, pas des produits réels du catalogue.

## 2. Destinations stables
### Smartphone
Conserver le dock existant : Accueil, Vendre, Stock, Alertes, Plus. Plus donne accès aux autres destinations autorisées. Les raccourcis circulaires d’accueil restent visibles sans défilement dans les formats validés.
### Tablette portrait et paysage
Conserver le rail : Accueil, Vendre, Stock, Comptes, Achats, Rapports, Réglages, Mon métier. Alertes via le contrôle existant ; Ma caisse et Journal via leurs entrées contextuelles/Plus. Même moteur de routes et mêmes objets qu’en smartphone.
### Contenu réel des destinations
- Accueil : Aujourd’hui, Mon attention, Mon activité, Opportunités. Chaque indicateur ouvre une liste filtrée expliquant sa valeur.
- Vendre : catalogue, panier courant, brouillons, ventes, factures, retours, réservations, accès Ma caisse.
- Stock : disponible, réservé, à statuer, quarantaine, en transfert ; mouvements, inventaires, transferts, lots et traçabilité.
- Comptes : clients et fournisseurs ; pièces, règlements, avances, avoirs et relevés. Aucun solde éditable.
- Achats : Achat direct, Commander et suivre, Réceptions, Lots et frais. Les deux parcours ne sont pas confondus.
- Rapports : ventes, stocks, achats, finance/rentabilité, comptes, caisses, activité, incidents et lots. Filtres conservés entre synthèse et détail.
- Alertes : Active, En traitement, Traitée ; niveaux Action immédiate, À traiter, À surveiller, Opportunité.
- Réglages : entreprise/établissements, utilisateurs/permissions, apparence, configuration, licences, sauvegarde/restauration, état de synchronisation.
- Mon métier : uniquement les fonctions spécifiques activées, sans dupliquer stock, comptes ou paiement.
- Application Administrateur distincte : clients commerciaux, licences, activations, configurations versionnées, historique commercial. Aucune émission de licence côté Client.

## 3. Contexte partagé et retour naturel
Une route transporte établissement, identifiant objet, filtres, origine et identifiant de brouillon. Les données sensibles ne sont pas copiées dans l’URL. Les écrans relisent l’objet autorisé.
- Produit ouvert depuis un panier : retour au même panier et à la même recherche.
- Client créé pendant une vente : association automatique à cette vente, sans recommencer.
- Fournisseur créé pendant un achat : retour à la ligne d’achat en cours.
- Réception ouverte depuis une commande : lot, fournisseur et lignes préremplis, jamais recréés.
- Alerte ouverte depuis l’accueil : objet exact puis retour au même filtre d’alertes.
- Facture ouverte depuis un compte client : paiement rattaché à la bonne pièce, puis relevé actualisé.
- Lot ouvert depuis le stock : accès fournisseur, facture, réception, coûts, mouvements et sous-lots.
- Changement d’établissement avec saisie en cours : conserver le brouillon dans son établissement d’origine ; ne pas déplacer son stock ou son client implicitement.
- Changement de thème, rotation ou passage portrait/paysage : aucun changement métier et aucune perte de saisie.

## 4. Parcours prioritaires détaillés
### VTE-01 · Vente rapide anonyme
Entrée : Vendre ou raccourci circulaire. Recherche par nom/référence/alias, choix de variante existante, quantité et unité pertinente. Panier visible ou accessible en un geste selon le format. Client anonyme par défaut, sans formulaire obligatoire. Encaisser ouvre les moyens de paiement ; validation unique. Après commit local : facture interne créée automatiquement, stock sorti, paiement et journal reliés. Confirmation avec Nouvelle vente, Voir facture, Partager. Échec de partage : la vente reste validée et la facture consultable. Ne pas revalider la vente pour réessayer le partage.
États : panier vide, produit absent, stock insuffisant, lot non vendable, quantité invalide, droit refusé, licence expirée, caisse non ouverte, écriture locale échouée. Conserver le panier tant que la transaction n’est pas confirmée.
### VTE-02 · Client identifié et crédit
Choisir ou créer le client depuis le panier. Crédit : autorisation distincte, plafond et dette actuelle relus à la validation. En dépassement, demande exceptionnelle au propriétaire ; aucun contournement silencieux. Le paiement partiel crée un restant dû calculé. Un encaissement ultérieur est une opération distincte, rattachée à la pièce ; il ne crée ni seconde vente ni seconde sortie de stock.
### VTE-03 · Prix négocié
Prix catalogue de référence ; prix transactionnel séparé. Ajustement unitaire, ligne, groupe ou panier selon droits. Calcul inverse et ventilation explicables. Le prix catalogue n’est pas modifié. Les règles de délégation et d’arrondi doivent être branchées avant recette ; le noyau isolé ne les certifie pas.
### VTE-04 · Brouillon et reprise
Enregistrement automatique du travail long ; aucun impact stock, caisse ou compte. Reprise par auteur/périmètre autorisé. Au retour, recontrôler prix, stock, licence et permissions ; un brouillon n’est pas une réservation. Les brouillons restent associés au magasin d’origine.
### ACH-01 · Achat direct
Fournisseur, lot existant/nouveau, articles, quantité native, conditionnement, prix, frais éventuels, payé, destination. Dans le contexte d’un lot, rattachement automatique. Validation contrôlée de la réception réellement acceptée ; aucune obligation artificielle de créer une commande préalable.
### ACH-02 · Commande suivie
Brouillon → commandée → confirmée → acompte/paiement → expédiée → transit → réception partielle/complète → contrôle → clôture. Les quantités commandées, confirmées, expédiées, reçues, acceptées, manquantes, endommagées et à statuer restent distinctes. Commander ne rend rien vendable.
### ACH-03 · Réception partielle
Préremplir le reliquat de commande. Saisir reçu puis répartir accepté/refusé/à statuer. Le système vérifie la cohérence, montre l’impact avant confirmation et ne rend disponible que l’accepté. Une nouvelle réception porte uniquement sur le reliquat. Les refus restent tracés et ne deviennent pas des pertes confirmées par défaut.
### STK-01 · À statuer
Depuis produit, lot ou alerte : quantité, constat, motif, justificatif facultatif. Retrait du vendable, conservation de l’origine. Décision autorisée distincte : réintégration, reclassement/réaffectation, quarantaine ou perte confirmée. Ne jamais transformer automatiquement un constat en destruction physique.
### STK-02 · Inventaire
Choisir périmètre, saisir compté, comparer théorique/compté, constater anomalie. La validation autorisée crée un mouvement d’ajustement ; jamais de remplacement du solde stock. Conserver auteur, vérificateur/validateur si requis et motif.
### STK-03 · Transfert
Source/destination → demande → acceptation → expédition → transit → réception → contrôle. Sous-lot destination lié au parent, coûts d’origine conservés, frais de transfert séparés. Aucune disponibilité destination anticipée ni promesse ferme fondée sur un stock distant ancien.
### CPT-01 · Compte et règlement
Ouvrir client/fournisseur → relevé → pièce → règlement. Afficher solde initial, mouvement, solde après chaque mouvement et solde final. Le montant saisi est un fait de paiement ; le solde est calculé. Retours/avoirs/avances ne sont pas remplacés par un champ « corriger le solde ».
### CSH-01 · Ma caisse
Ouverture avec fonds réel, vendeur, magasin et heure. Pendant session : mouvements par moyen de paiement. Clôture : montants réellement comptés, comparaison théorique, écarts et motifs, alerte si nécessaire. Un écart n’est pas effacé par validation.
### ALT-01 · Traitement d’alerte
Ouvrir une alerte ne la traite pas. Action métier sur l’objet concerné ; statut En traitement puis Traitée après résultat et validation si nécessaire. Regrouper les alertes similaires. Conserver les alertes traitées dans l’historique.
### EXP-01 · Import/export ciblé
Sélectionner exactement les référentiels à modifier/enrichir. Conserver identifiants internes. Réimport : aperçu ajouts/modifications/inchangés/erreurs, correction puis confirmation. Les événements validés ne sont jamais modifiables par import. Export et import sont journalisés.
### RES-01 · Sauvegarde/restauration
Persistance locale immédiate distincte de la sauvegarde. Archive portable chiffrée, contrôle d’intégrité, récupération indépendante et restauration hors ligne. Une restauration ne remplace jamais silencieusement une base active. Le choix technique final reste ouvert et non implémenté ici.

## 5. Spécificités métier sans duplication
- Bar & Restaurant : séance/table/commandes → même panier et même moteur de paiement ; groupé, individuel, hybride, mixte. Les boissons ne passent pas artificiellement en cuisine. Cuisine simple par portions, recettes avancées facultatives.
- Quincaillerie : quantité native et conversions distinctes ; unités et conditionnements réels, découpes/reliquats avec confirmation humaine. Pas de modification silencieuse du rendement.
- Mode & Shopping : variantes réelles uniquement ; variante jamais approvisionnée inexistante, variante épuisée conservée à zéro. Marque facultative ; modèle non imposé comme étage supplémentaire.
- High-Tech : unité physique IMEI/série/les deux/N/A explicite ; état commercial et physique, garantie, coût spécifique. Packs composés : composants réellement sortis, pas de faux stock.
- Alimentation : batch fabricant distinct du lot d’approvisionnement ; date connue/contrôle physique/aucun suivi explicite. FEFO physique distinct du CMP financier. Péremption peut isoler le vendable, jamais confirmer la destruction.

## 6. États et ergonomie communs
Chaque fiche d’écran doit couvrir vide, chargement, erreur, hors connexion, droit refusé, lecture seule et succès. Une action principale claire ; détails progressifs ; clavier adapté ; libellé visible ; retour à l’origine. Éviter les confirmations en chaîne : confirmer les impacts sensibles, pas chaque consultation.
Les permissions filtrent les menus ET les commandes. Une URL profonde ou un bouton réactivé ne donne aucun droit. Les vues caissier ne chargent pas les coûts/marges non autorisés. Le rôle ne remplace ni la licence ni le périmètre magasin.
Licence métier expirée : données préservées, consultation/export/sauvegarde/renouvellement possibles selon permissions ; nouvelles opérations concernées bloquées. Expert expiré : configuration déployée toujours exploitable, modifications avancées bloquées.

## 7. Critères d’acceptation transversaux
1. Une validation = un résultat métier, même après double appui ou reprise.
2. Vente, facture, stock, paiement, compte et audit atomiques.
3. Une interruption ne laisse pas une demi-vente.
4. Aucun mouvement métier à partir d’un brouillon.
5. Aucune fuite inter-entreprise/inter-magasin ni élévation de droit.
6. Les cinq métiers réutilisent les mêmes invariants sans perdre leurs spécificités.
7. Le rail, le dock, les couleurs et les pictogrammes validés restent inchangés.
8. Tests natifs rotation/clavier, accessibilité et appareils bas de gamme avant recette.
9. Synchronisation et cryptographie ne sont pas déclarées résolues par des tests locaux.
10. Aucune fonctionnalité non implémentée présentée comme un bouton de production actif.
