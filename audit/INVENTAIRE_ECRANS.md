# Inventaire des écrans et écarts CP-AUDIT01

Toutes les lignes restent NON VALIDÉES SUR ANDROID. Une correction de source n’est pas une recette visuelle.

| ID | Écran | Référence | Existant | Intervention | Reste / verdict |
|---|---|---|---|---|---|
| S00 | Accueil | home | Grande tuile, actions, indicateurs, priorités et opérations. | Masque photo, opacité, largeur, liseré et composition tablette intermédiaire corrigés dans les sources. | KPI différents de la maquette pour ne pas afficher de faux chiffres ; activité/priorités encore empilées ; tailles et proportions natives à comparer. |
| S01 | Vendre | sale | Recherche, produits, client, panier, validation. | Articles expirés exclus de la proposition de vente ; composants communs corrigés. | Catalogue encore en liste et non grille ; panier non permanent sur tablette ; composition différente. NON CONFORME. |
| S02 | Stock & réceptions | stock | Produits, approvisionnements, filtres, réceptions, décisions, quarantaine, comptages. | Cartes et dialogues partagés corrigés. | Écran long regroupant plusieurs responsabilités ; grille liste-détail non réalisée ; hiérarchie des actions à reprendre. |
| S03 | Ma caisse | sale / extension | Ouverture et clôture, montants par moyen. | Composants communs seulement. | Pas de maquette dédiée ; appliquer le système commun puis vérifier sur Android. |
| S04 | Factures | sale / extension | Recherche, périodes UTC, filtres, pagination, consultation, partage. | Dialogues et cartes partagés. | Organisation des filtres, liste-détail tablette et états à reprendre ; partage natif non exécuté. |
| S05 | Journal | extension | Recherche, dates UTC, pages et détails avant/après. | Composants communs seulement. | Très forte densité ; filtres et détail doivent être organisés selon le système de référence. |
| S06 | Clients & comptes | clients | Création client, plafond, relevé, règlement et reçus. | Composants communs seulement. | Pas de comptes fournisseurs ; grille/tablette absente ; relevé natif non testé. |
| S07 | Rapports | reports | Ventes, encaissements et créances ; période et partage texte. | Composants communs seulement. | Coûts absents ; composition en deux cartes non reprise ; ne pas recopier les montants fictifs du HTML. |
| S08 | Achats | buy | Carte de renvoi vers Stock. | Composants communs seulement. | Ce renvoi n’est pas un écran Achats conforme : manque liste des lots, synthèse et contrôle contextualisé. |
| S09 | Alertes | alerts | Caisse fermée, attente, expiration et quarantaine. | Composants communs seulement. | Pas de cycle persistant Active/En traitement/Traitée ni grille de priorités ; pas de notifications système. |
| S10 | Réglages | settings | Préférences locales et avertissements. | Quatre sections officielles rétablies ; grille 2 colonnes dès 900 dp ; apparences existantes conservées à part ; texte inventaires corrigé. | Rendu natif non validé ; configuration Expert, sauvegarde et licence restent explicitement indisponibles. |
| S11 | Plus / destinations | more | Menu modal des destinations existantes. | Dialogue commun rapproché de la référence. | La maquette montre une page de cartes ; le natif reste modal. Mon métier manque ; ne pas ajouter une fausse fonction. |
| S12 | Inventaires | stock / extension | Dossiers, saisies, conflits, récapitulatif, annulation et validation. | Composants communs et bornage du parseur zéro. | Pas de maquette dédiée ; densité, clavier, grands textes, rotation et tablette à vérifier. |
| S13 | Premier lancement | extension | Nom magasin, opérateur, métier. | Aucune nouvelle fonctionnalité. | Onboarding expérimental sans authentification/licence/langue ; non conforme à l’onboarding final. |
| D01 | Formulaires génériques | modal | Produit, approvisionnement, réception, comptage, caisse, règlement, périodes. | Largeur maximale 490 dp, suppression du bandeau et pied contrastés, surface simple, arrondi 28, fermeture et actions conservées. | Pas de captures natives ; focus, clavier, défilement et actions empilées à valider. |
| D02 | Sélecteur client | modal | Recherche et choix anonyme/identifié. | Dialogue partagé. | Interaction et persistance du panier non testées sur Android. |
| D03 | Historique de stock | modal | Mouvements paginés, compartiments et soldes. | Dialogue partagé. | Densité et lecture tablette à reprendre. |
| D04 | Relevé de compte | modal | Solde initial, mouvements, solde final. | Dialogue partagé. | Pas de relevé fournisseur ; ergonomie native à vérifier. |
| D05 | Facture | modal | Original et situation actuelle distincts. | Dialogue partagé. | Présentation documentaire à améliorer ; partage texte uniquement. |