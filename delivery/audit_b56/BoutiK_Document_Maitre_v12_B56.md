# Document maître cumulatif BoutiK · v9 · 23 novembre 2026

Socle v8 conservé intégralement ci-dessous, suivi de l’addendum C6.

# Document maître cumulatif BoutiK · v8 · 23 novembre 2026

Mise à jour cumulative : socle v7 conservé intégralement ci-dessous, suivi de l’addendum C5.

# Plateforme de gestion multi-commerce pour le Cameroun

## Document maître cumulatif de vision, décisions fonctionnelles et points ouverts

**Porteur du projet :** Herbert Jiegne Jiegne  
**Date de consolidation :** 19 novembre 2026  
**Version :** 6.0 + addendum consolidé  
**Statut :** point de contrôle maître cumulatif  
**Finalité :** permettre la reprise du projet par Herbert, une autre équipe produit, un architecte logiciel ou un développeur sans recommencer la réflexion depuis zéro.

---

# 1. Rôle du présent document

Ce document constitue la référence fonctionnelle maîtresse du projet à la date indiquée. Il regroupe les décisions prises au fil de plusieurs jours de conception et remplace les synthèses précédentes lorsqu'elles sont incomplètes ou contradictoires.

Il doit servir à :

- préserver la continuité du projet ;
- distinguer les décisions verrouillées des sujets encore ouverts ;
- éviter de rediscuter inutilement des points déjà tranchés ;
- transmettre la vision à une autre personne ou équipe ;
- préparer le cahier des charges, l'architecture de données, les maquettes et le développement ;
- construire plus tard un Guide Expert de paramétrage ;
- conserver les motifs ayant conduit aux choix actuels.

## Règle de continuité

Avant de rouvrir une brique, il faut vérifier dans ce document :

1. ce qui est déjà verrouillé ;
2. ce qui a été corrigé ou remplacé ;
3. ce que la nouvelle brique hérite du socle commun ;
4. ce qui nécessite réellement une nouvelle décision.

## Fréquence des prochaines mises à jour

Le document maître doit être mis à jour :

- à la fermeture d'une brique importante ;
- après environ 10 à 15 échanges substantiels ;
- immédiatement après une correction structurante ;
- avant une interruption importante si plusieurs choix ont été effectués.

---

# 2. Vision générale du produit

Construire une plateforme de gestion multi-commerce riche, fiable et adaptée au contexte camerounais, destinée aux petits et moyens commerces formels ou informels.

Elle doit pouvoir convenir :

- au commerçant travaillant seul ;
- au propriétaire d'un commerce avec gérant et vendeurs ;
- au propriétaire de plusieurs magasins ;
- à une structure organisée voulant une gestion approfondie ;
- à un expert chargé de configurer précisément le système d'un client.

## Principes directeurs

### 2.1 Simplicité opérationnelle

L'application doit être simple à prendre en main malgré la richesse du moteur.

### 2.2 Intuitivité

Les actions quotidiennes doivent être compréhensibles au premier regard. Les boutons, libellés, parcours et écrans doivent guider naturellement l'utilisateur.

### 2.3 Rapidité

Une opération simple ne doit pas nécessiter de traverser plusieurs écrans sans nécessité.

### 2.4 Clarté

Seules les informations utiles à l'action en cours doivent être mises en avant.

### 2.5 Progressivité

Les informations et options supplémentaires apparaissent dans le contexte approprié, par exemple au moyen de commandes comme **Ajouter des détails**, sans encombrer le parcours principal.

### 2.6 Puissance

La simplicité en façade ne doit jamais signifier une architecture pauvre derrière.

### 2.7 Réalisme terrain

> L'application ne demande que les informations que l'utilisateur peut raisonnablement connaître, saisir et maintenir correctement.

Une donnée précise mais fausse ou non maintenue est moins utile qu'une donnée plus simple mais fiable.

### 2.8 Traçabilité

Toute opération importante doit permettre de savoir :

- qui a fait quoi ;
- quand ;
- où ;
- sur quel produit, compte, lot, magasin ou document ;
- pourquoi ;
- avec quel impact.

### 2.9 L'utilisateur saisit les faits, le système calcule

L'utilisateur saisit ce qui s'est réellement produit. Le système calcule les coûts, soldes, marges, états, alertes et indicateurs.

---

# 3. Méthode de conception retenue

Pour chaque nouvelle brique :

1. rappeler brièvement les mécanismes déjà verrouillés qui s'appliquent ;
2. identifier uniquement les spécificités nouvelles ;
3. demander les décisions nécessaires ;
4. verrouiller la brique ;
5. mettre à jour le document maître au moment approprié.

Les blocs déjà clôturés ne doivent pas être reconstruits sans nouveau cas métier réel.

---

# 4. Familles de commerces retenues pour la V1

1. **Bar & Restaurant**
2. **Quincaillerie**
3. **Mode & Shopping**
4. **Téléphonie & High-Tech**
5. **Alimentation & Supérette**

## Familles reportées

- dépôt de boissons spécialisé ;
- beauté et cosmétique ;
- pièces auto et moto ;
- boulangerie et pâtisserie ;
- salons de coiffure et instituts ;
- poissonnerie et boucherie spécialisées ;
- électroménager étendu ;
- réparation et maintenance ;
- couture et confection ;
- intrants agricoles ;
- pressing et laverie.

Elles ne sont pas abandonnées, mais ne doivent pas disperser la V1.

---

# 5. Organisation multi-entreprise et multi-établissements

La hiérarchie doit pouvoir gérer :

`Compte propriétaire → Entreprise → Magasins/Établissements/Entrepôts → Utilisateurs → Stocks et opérations`

Le propriétaire dispose :

- d'une vue globale ;
- d'une vue par magasin ;
- d'un stock consolidé ;
- d'un stock par emplacement ;
- d'indicateurs et alertes globaux ou locaux.

## Code établissement

Chaque magasin reçoit un code unique de trois caractères dans l'entreprise.

Exemples :

- Akwa : `AKW` ;
- Bastos : `BST` ;
- Bonamoussadi : `BON`.

Ce code alimente les références internes automatiques.

---

# 6. Références internes automatiques

Exemples :

- commande : `AKW-CMD-2026-000001` ;
- lot : `AKW-LOT-2026-000001` ;
- réception : `AKW-REC-2026-000001` ;
- transfert : `AKW-BST-TRF-2026-000042` ;
- retour fournisseur : `AKW-RTF-2026-000001` ;
- facture interne : référence automatique distincte du numéro fournisseur.

Le mode de configuration approfondie pourra adapter la convention, mais la génération reste automatique pour éviter les doublons.

---

# 7. Standard, Expert, configuration ciselée et futur Light

## 7.1 Mode Standard

Le Standard est l'expérience normale d'exploitation.

Il doit être :

- riche ;
- intuitif ;
- rapide ;
- clair ;
- progressif ;
- professionnel.

Les fonctions nécessaires sont présentes, mais les capacités de construction et d'activation architecturale ne sont pas visibles partout.

## 7.2 Mode Expert

Le mode Expert utilise le même moteur et les mêmes données que le Standard, mais révèle les capacités de paramétrage :

- ajouter des fonctions ;
- ajouter des champs ;
- activer ou désactiver des mécanismes ;
- choisir des méthodes de calcul ;
- personnaliser les variantes ;
- régler les alertes ;
- régler les coûts ;
- personnaliser les permissions ;
- construire des parcours.

> Expert = Standard + capacités de configuration visibles.

## 7.3 Configuration ciselée d'un établissement

L'expert ou le propriétaire autorisé sélectionne les capacités pertinentes, éventuellement issues de différents niveaux de profondeur, puis verrouille le résultat.

Une fois verrouillée :

- les employés voient uniquement les fonctions utiles ;
- les boutons d'ajout ou d'activation architecturale disparaissent ;
- l'application ressemble à un produit conçu spécifiquement pour ce commerce.

Le verrouillage n'est pas irréversible. Une personne autorisée peut déverrouiller, modifier et reverrouiller. Chaque changement est journalisé avec date d'effet.

## 7.4 Futur Light

Le Light reste un sujet futur ouvert.

Il pourrait devenir :

- une expérience extrêmement simplifiée ;
- une offre moins coûteuse ;
- voire une application distincte partageant certains moteurs.

Le produit principal actuel ne doit pas être appauvri à cause du futur Light.

---

# 8. Profils utilisateurs

## 8.1 Propriétaire

Mission : comprendre, contrôler et décider.

Accès par défaut :

- tableau de bord ;
- magasins ;
- coûts ;
- marges ;
- résultats ;
- employés ;
- permissions ;
- paramètres ;
- validations sensibles ;
- journal complet.

## 8.2 Gérant

Mission : faire vivre les données opérationnelles et économiques du commerce.

Responsabilités :

- approvisionnements ;
- fournisseurs ;
- catalogue ;
- lots ;
- stocks ;
- inventaires ;
- transferts ;
- charges ;
- incidents ;
- contrôle des caisses.

Aucun plafond artificiel de dépenses ne lui est imposé par défaut. Le contrôle repose sur la traçabilité.

## 8.3 Vendeur/Caissier

Mission : vendre et encaisser.

Fonctions principales :

- Vendre ;
- Ma caisse ;
- Mes ventes ;
- Produits ;
- Retours ;
- Incidents.

Il ne voit pas par défaut les prix d'achat, coûts de revient, marges ou données stratégiques.

## 8.4 Employé

Rôle flexible pour magasinier, serveur, cuisinier, réceptionnaire, responsable stock, etc.

---

# 9. Permissions et profils personnalisés

Groupes de permissions :

- Vente & Caisse ;
- Produits & Catalogue ;
- Stock & Inventaire ;
- Achats & Approvisionnement ;
- Fournisseurs ;
- Clients ;
- Charges & Dépenses ;
- Transferts ;
- Incidents & Contrôle ;
- Finance & Analyses ;
- Administration.

Un profil personnalisé peut être créé et réutilisé.

Permissions particulièrement sensibles :

- voir les marges ;
- modifier les méthodes de calcul ;
- modifier les permissions ;
- autoriser un dépassement de crédit ;
- modifier la sécurité ;
- accéder au journal complet.

Toute modification des droits est tracée.

---

# 10. Fiche employé

## Obligatoire

- nom ;
- prénom ;
- téléphone ou identifiant ;
- rôle ;
- magasin(s) d'affectation ;
- statut actif/inactif.

## Complémentaire

- photo ;
- adresse ;
- ville ;
- pièce d'identité ;
- expiration ;
- contrat de travail ;
- date d'embauche ;
- contact d'urgence ;
- documents ;
- notes.

Les documents ne doivent pas empêcher un petit commerce de créer rapidement un employé.

---

# 11. Journal permanent et traçabilité

> Une validation change le statut, mais n'efface jamais l'histoire.

Chaque événement conserve :

- auteur ;
- rôle ;
- appareil ;
- magasin ;
- date et heure ;
- objet ;
- montant ou quantité ;
- motif ;
- justificatifs ;
- vérificateur ;
- validateur ;
- ancien état ;
- nouvel état ;
- commentaires ;
- historique des modifications.

Filtres : période, magasin, utilisateur, produit, client, fournisseur, lot, montant, événement, statut.

---

# 12. Moteur d'alertes

Niveaux :

- **Action immédiate** ;
- **À traiter** ;
- **À surveiller** ;
- **Opportunité**.

La priorité dépend :

- de la gravité ;
- de l'urgence ;
- de l'ancienneté ;
- du montant exposé ;
- de la répétition ;
- de l'impact commercial.

Certaines alertes sont critiques immédiatement. D'autres évoluent avec le temps.

Une alerte traitée reste consultable.

---

# 13. Tableau de bord propriétaire

Quatre zones :

1. **Aujourd'hui** : ventes, encaissements, marge, dépenses, créances ;
2. **Mon attention** : alertes actionnables ;
3. **Mon activité** : magasins, produits, stocks, vendeurs, caisses ;
4. **Opportunités** : tendances et recommandations.

Le tableau de bord doit permettre de comprendre rapidement la situation sans afficher toutes les données en vrac.

---

# 14. Vente, prix et panier

## Recherche et sélection

- nom ;
- référence ;
- alias ;
- photo ;
- variante ;
- disponibilité ;
- quantité ;
- unité/conditionnement.

## Prix

Le prix catalogue est une référence. Le prix réel peut être modifié à la hausse ou à la baisse.

Niveaux de modification :

1. prix unitaire ;
2. total d'une ligne ;
3. total d'un groupe de lignes ;
4. total du panier.

Le système réalise les calculs inverses et ventile les ajustements pour préserver l'analyse des marges.

Le prix catalogue n'est jamais modifié par une négociation ponctuelle.

## Gros et semi-gros

Fonction avancée transversale avec paliers par quantité ou conditionnement.

Exemple :

- 1 à 9 paquets : 8 000 F ;
- 10 à 49 : 7 500 F ;
- 50 et plus : 7 000 F.

Le tarif reste négociable.

---

# 15. Facturation

Toute vente génère automatiquement une facture numérique interne, même anonyme.

Le client peut demander un partage par WhatsApp, message ou autre moyen. L'impression n'est pas obligatoire.

Le propriétaire choisit et verrouille un modèle de facture comportant les informations de l'établissement.

---

# 16. Caisse

## Ouverture

- vendeur ;
- magasin ;
- fonds de caisse ;
- date et heure.

## Clôture

Le vendeur déclare les montants réels par moyen de paiement. Le système compare au théorique et crée une alerte en cas d'écart.

---

# 17. Comptes clients

Types :

- anonyme ;
- particulier ;
- entreprise ;
- client autorisé à crédit.

> Le solde client résulte des mouvements et n'est jamais saisi directement.

Mouvements : achats, paiements, crédits, acomptes, avoirs, retours, remboursements, ajustements justifiés.

## Crédit

- autorisation distincte ;
- plafond ;
- blocage en cas de dépassement ;
- demande exceptionnelle au propriétaire ;
- historique complet.

## Relevé

Le relevé doit montrer ligne par ligne le solde initial, les mouvements, le solde après chaque mouvement et le solde final.

---

# 18. Réservations clients

Une réservation comprend : client, produits, quantités, acompte, date de retrait, solde, statut et historique.

Le stock réservé n'est plus disponible à la vente.

États : créée, confirmée, à retirer, retirée, annulée, expirée, remboursée.

Une réservation expirée ne libère pas automatiquement le stock sans décision du commerce.

---

# 19. Fournisseurs

## Fiche internationale

Obligatoire : identité, pays, type, au moins un contact, devise.

Compléments : adresse, ville, personne-ressource, site, conditions, délais, coordonnées bancaires, catalogues, documents et notes.

Les identifiants s'adaptent au pays.

## Relation

`Produit/Variante ↔ Ligne d'approvisionnement ↔ Fournisseur ↔ Facture ↔ Lot ↔ Prix ↔ Date`

Un même produit peut venir de plusieurs fournisseurs et un même fournisseur peut proposer différents prix dans le temps.

> Le solde fournisseur résulte des mouvements et n'est jamais saisi directement.

La comparaison doit porter surtout sur le coût rendu, tout en tenant compte plus tard de la qualité, des délais et de la fiabilité.

Le bloc Fournisseurs est conceptuellement fermé. Les analyses de score fournisseur restent des extensions futures.

---

# 20. Commandes, achats et réceptions

## 20.1 Deux parcours

### Achat direct

Pour enregistrer rapidement une opération déjà réalisée et reçue.

Minimum : fournisseur, lot, articles, quantités, conditionnement natif, prix, frais globaux éventuels, montant payé, magasin de destination.

### Commander et suivre un approvisionnement

Cycle complet :

`Brouillon → Commandée → Confirmée → Paiement/Acompte → Expédiée → En transit → Réception partielle/complète → Contrôle → Clôture`

Sorties : annulation, annulation partielle, litige.

## 20.2 Le Lot reste central

Un achat direct ne crée pas systématiquement un nouveau lot.

L'utilisateur choisit :

- lot existant ;
- nouveau lot.

S'il travaille déjà dans le contexte d'un lot, le rattachement est automatique.

## 20.3 Quantités distinctes

Le système doit distinguer :

- commandée ;
- confirmée ;
- expédiée ;
- reçue ;
- acceptée ;
- manquante ;
- endommagée ;
- à statuer.

Une commande n'augmente jamais le stock disponible.

---

# 21. Catalogue transversal

Modèle :

`Catégorie → Sous-catégorie → [Segment] → [Marque] → Produit/Modèle → Variante → [Format/Emballage] → Conditionnements → Conversions`

Les éléments entre crochets sont facultatifs.

Le lot, le fournisseur et le coût ne font pas partie de l'identité catalogue.

## Création

Informations essentielles, puis **Ajouter des détails** pour les champs facultatifs.

## Alias

Les appellations locales doivent être recherchables.

## Import Excel

Téléchargement du modèle, remplissage, import, validation, aperçu, correction, confirmation.

La saisie écran et l'import Excel utilisent le même moteur.

---

# 22. Format/Emballage, conditionnement et conversion

## Format/Emballage

Exemples : bouteille, canette, brique, sachet, pot, flacon, bidon, tube, barquette, fût, vrac.

## Conditionnement

Exemples : unité, pack, paquet, boîte, carton, casier, sac, palette, rouleau, couronne, botte.

Un utilisateur peut créer un format ou conditionnement personnalisé.

## Quantité native

La forme réellement achetée reste enregistrée telle quelle.

Exemple : `2 palettes + 3 cartons` reste l'entrée historique.

## Équivalences

Le moteur calcule les équivalences sans remplacer la donnée native.

Les conversions sont demandées uniquement lorsqu'elles deviennent nécessaires.

## Conditionnement dénombrable

Exemple : 1 casier = 12 bouteilles. Conversion déterministe.

## Conversion physique ou découpe

Exemple : 1 rouleau ≈ 100 m. Le stock converti peut nécessiter vérification.

---

# 23. Lot d'approvisionnement et ligne d'approvisionnement

## Lot

Regroupement logique d'une opération ou campagne d'approvisionnement contenant produits, fournisseurs, factures, dates, documents et coûts communs.

Un lot peut contenir plusieurs fournisseurs et factures.

## Ligne d'approvisionnement

C'est elle qui relie :

- produit/variante ;
- lot ;
- fournisseur ;
- quantité native ;
- conditionnement ;
- prix ;
- facture ;
- réception ;
- magasin.

Un produit n'appartient pas à un seul lot. Une variante peut avoir une infinité de lignes d'approvisionnement.

---

# 24. Coûts directs et coût rendu magasin

Chaque charge peut être répartie selon :

- affectation directe ;
- poids ;
- volume ;
- cartons ;
- quantité ;
- valeur ;
- règle manuelle.

Formule :

`Charge attribuée = charge totale × base de la ligne ÷ base totale`

Le coût rendu comprend le prix d'achat et les coûts directs attribués.

Le système propose la méthode, explique son choix et laisse la correction autorisée.

---

# 25. Valorisation du stock

## Produits interchangeables

Coût moyen pondéré par défaut.

## FIFO

Disponible comme méthode paramétrable.

## Identification spécifique

Utilisée pour les unités individualisées, notamment High-Tech.

Les lots, fournisseurs et coûts historiques restent conservés quelle que soit la méthode.

---

# 26. Charges d'exploitation et coût complet estimé

Niveaux :

1. coût rendu magasin ;
2. marge brute ;
3. charges d'exploitation ;
4. résultat du commerce ;
5. coût complet estimé.

Méthode proposée par défaut :

`K = charges d'exploitation retenues ÷ coûts rendus retenus`

`Coût complet estimé = coût rendu × (1 + K)`

Le terme estimé est obligatoire, car la ventilation des charges dépend d'une convention.

Lissage : budget annuel au démarrage, puis moyenne glissante lorsque l'historique devient suffisant.

Options avancées : coût direct, chiffre d'affaires, unités vendues, catégorie, magasin, surface, règle personnalisée.

Le propriétaire décide du prix de vente.

---

# 27. Stock et mouvements

> Le stock n'est jamais modifié directement. Il résulte des mouvements.

Mouvements : réception, vente, retour client, retour fournisseur, transfert, casse, perte, vol constaté, ajustement d'inventaire.

États : disponible, réservé, défectueux/quarantaine, en transfert, à statuer, sorti.

---

# 28. Transferts et sous-lots

Un transfert vers un autre magasin crée un sous-lot lié au lot parent.

Il conserve l'origine et ajoute les coûts du déplacement.

Chaîne :

`Produit → Sous-lot destination → Lot parent → Fournisseur → Facture → Coût origine → Frais transfert → Coût destination`

Étapes : demande, acceptation, expédition, transit, réception, contrôle.

Le prix de vente peut être uniforme ou différent par magasin. Il n'est jamais modifié automatiquement.

---

# 29. Inventaires physiques

L'inventaire compare stock théorique et stock compté.

Types : complet, catégorie, marque, zone, partiel, ciblé.

Un écart crée une anomalie. Après validation, un mouvement d'ajustement est créé.

---

# 30. Statut transversal « À statuer »

Un produit retiré du stock vendable n'est pas encore une perte définitive.

Cycle :

`Disponible → À statuer → Décision → Réintégration / Reclassement-Réaffectation / Quarantaine / Perte confirmée`

La rentabilité n'est affectée comme perte qu'après décision autorisée.

Le propriétaire voit séparément :

- pertes confirmées ;
- valeur des marchandises à risque en attente de décision.

---

# 31. Module Bar & Restaurant

## Configurations

- Bar ;
- Restaurant ;
- Bar-Restaurant ;
- Snack/Vente rapide.

## Cuisine

Standard : portions préparées, vendues, offertes, restantes, retournées ou perdues.

Avancé : recettes, ingrédients, coût théorique, consommations et écarts.

Les deux moteurs existent, mais le détail recette n'est pas imposé.

## Plan de salle

Facultatif mais graphique lorsqu'activé.

Zones, tables, capacité habituelle et occupation réelle.

## Séance de table

Archive distincte comportant nombre de personnes, horaires, serveur, commandes, déplacements, paiements et clôture.

## Commandes

- groupe ;
- individuel ;
- hybride.

Dans un bar, une bassine ou un grand groupe de boissons peut être rattaché à la table sans essayer d'identifier qui a consommé quoi.

## Paiements

Groupé, par place, personnalisé, mixte, plusieurs payeurs.

## Déplacements

Personne avec consommations, personne seule ou sélection de lignes.

## Temps

Installation, prise en charge, préparation, service, paiement, durée d'occupation.

Les boissons ne traversent pas artificiellement la cuisine.

## Emballages

Pleins, vides, casiers, casse, consignes éventuelles.

## Configuration

La granularité maximale fiable est choisie pour l'établissement, puis verrouillée.

---

# 32. Module Quincaillerie

## Multi-unités

Une même référence peut être achetée et vendue sous des formes différentes.

Exemples : carton, paquet, kg, pièce, rouleau, mètre, palette, sac.

Le système conserve la quantité native et calcule les équivalences.

## Reliquats et découpes

Stock théorique différent du stock physique possible.

Pas de seuil obligatoire. Le moteur détecte les reliquats à vérifier selon l'unité de vente et l'historique.

L'humain confirme les chutes et rebuts.

## Rendement observé

Le système peut proposer d'améliorer un coefficient de conversion à partir des inventaires, sans le modifier silencieusement.

## Catalogue technique

Catégories : Électricité, Plomberie, Visserie, Construction, Peinture, Outillage, Serrurerie, Protection.

Les caractéristiques dépendent de la catégorie.

Les appellations locales et les fiches techniques sont prises en charge.

---

# 33. Module Mode & Shopping

Structure :

`Catégorie → Sous-catégorie → Segment → [Marque] → Produit/Modèle → Variantes réelles`

Segments : Homme, Femme, Enfant, Bébé, Unisexe.

Variantes : taille, pointure, couleur ou autre dimension pertinente.

## Règle définitive sur le zéro

- variante jamais approvisionnée : inexistante ;
- variante déjà approvisionnée puis épuisée : existante à stock zéro.

La matrice ne génère jamais automatiquement toutes les combinaisons mathématiques.

## Héritage

La variante hérite du modèle, mais peut avoir sa propre photo, référence, code-barres ou prix.

Le coût peut différer selon variante et approvisionnements.

Collection, matière, coupe et autres données restent dans **Ajouter des détails**.

Le bloc est conceptuellement fermé.

---

# 34. Module Téléphonie & High-Tech

## Identité individuelle

Chaque unité peut posséder :

- IMEI ;
- numéro de série ;
- les deux ;
- N/A explicitement choisi.

L'absence d'identifiant ne doit pas être un simple oubli silencieux.

## État commercial

Neuf, reconditionné, occasion, boîte ouverte, démonstration, autre.

## État physique

Excellent, très bon, bon, acceptable, endommagé, avec détails et photos.

## Prix

Chaîne d'héritage :

`Prix modèle → Prix variante → Prix unité physique → Prix transactionnel`

L'état commercial et physique peut fortement modifier le prix.

## Garantie

Attachée à l'unité et à la vente : magasin, fournisseur, constructeur, aucune, autre, avec durée.

## Identification spécifique

Le coût réel de l'appareil vendu est utilisé.

## Packs

- pack acheté comme tel ;
- pack commercial permanent ;
- groupe ponctuel de lignes dans le panier.

Un pack composé ne crée pas un faux stock. La disponibilité est calculée depuis les composants. À la vente, les composants sortent individuellement. Le prix est ventilé pour analyser les marges.

Le bloc est conceptuellement fermé.

---

# 35. Module Alimentation & Supérette

## Lot fabricant/Batch

Distinct du lot d'approvisionnement.

Un approvisionnement peut contenir plusieurs batches fabricant avec dates différentes.

## Modes de suivi de conservation

### Date connue

Batch, expiration/durabilité, FEFO et alertes.

### Contrôle physique

Pas de fausse date. Vérification périodique groupée et constat humain.

### Aucun suivi

Pour éponge, aiguille, ustensile ou produit non concerné.

N/A doit être explicitement choisi et peut être appliqué à une série de lignes.

## FEFO

Le stock expirant le plus tôt doit être utilisé en premier. Cela reste distinct de la méthode financière de valorisation.

## Péremption

Une date objective peut isoler automatiquement le stock du stock vendable, mais ne confirme pas sa destruction physique.

## Produits frais sans date

Jamais de mise au rebut automatique. Le système rappelle ; l'humain constate.

## Promotion préventive

Le système peut suggérer une promotion lorsqu'un stock risque de rester à l'expiration. Il ne modifie jamais automatiquement le prix.

## Perte

Uniquement après confirmation via le statut À statuer.

Le bloc est conceptuellement fermé.

---

# 36. Synchronisation et fonctionnement hors connexion

## Statut

> **Sujet critique ouvert, non verrouillé, à travailler par itérations et prototypes.**

## Socle provisoire retenu

- offline-first ;
- base locale sur chaque appareil ;
- synchronisation par événements, pas par écrasement de stock final ;
- point central par magasin ;
- routeur Wi-Fi local comme canal principal envisagé ;
- Nearby/Wi-Fi Direct/hotspot comme secours à étudier ;
- fichiers incrémentaux chiffrés et signés pour sites éloignés ;
- identifiants techniques uniques ;
- imports idempotents ;
- conflits jamais supprimés silencieusement ;
- stock distant ancien considéré indicatif ;
- réservation distante soumise à confirmation ;
- transfert physique intermagasin tracé ;
- serveur local du client comme évolution possible.

## Point central magasin

Le point central consolide les événements locaux, le catalogue, les paramètres et les autorisations. Les appareils continuent à travailler hors connexion.

## Canaux potentiels

1. Wi-Fi local avec routeur ;
2. Nearby Connections ;
3. Wi-Fi Direct ;
4. hotspot local ponctuel ;
5. fichier manuel.

Le choix final et l'ordre exact restent à prototyper.

## Fichier de synchronisation

Format propriétaire tel que `.csync`, versionné, compressé, chiffré, signé et incrémental.

Il transporte des événements : ventes, paiements, réceptions, transferts, décisions, paramètres, documents nécessaires et accusés de réception.

Un rapport lisible séparé peut accompagner le fichier opérationnel.

## Conflits

- même IMEI vendu deux fois : conflit critique ;
- quantité consolidée négative : investigation ;
- réservation distante non confirmée : pas de promesse ferme ;
- retrait physique intermagasin : confirmation source/destination ou statut non confirmé.

## Technologie

Couchbase Lite reste un candidat à prototyper, pas une décision finale. Il faut comparer avec Room/SQLite + journal d'événements développé en interne et éventuellement une autre solution.

## Questions ouvertes

- comportement exact d'Internet en parallèle des réseaux locaux ;
- redondance entre canaux ;
- rôle exact du point central ;
- protocole `.csync` détaillé ;
- chiffrement/signature ;
- photos et pièces jointes ;
- conflits avancés ;
- reprise après perte d'appareil ;
- serveur local du client ;
- licences et coûts technologiques ;
- compatibilité appareils bas de gamme.

---

# 37. Décisions explicitement écartées

- développer toutes les familles dès la V1 ;
- plafonds artificiels pour le gérant ;
- identité obligatoire pour chaque petite vente ;
- validation de chaque crédit sous plafond ;
- plafond automatique de négociation ;
- modification du prix catalogue après négociation ;
- modification directe du stock ;
- suppression d'un historique validé ;
- fusion des origines fournisseur ;
- poids obligatoire pour chaque unité ;
- perte anormale automatiquement répartie sur les autres articles ;
- changement automatique du prix après hausse du coût ;
- insertion non transparente des charges générales dans le coût produit ;
- suivi individuel impossible dans un bar à commande collective ;
- création automatique de variantes jamais commercialisées ;
- perte financière automatique dès le placement à statuer ;
- promesse ferme sur stock distant obsolète ;
- écrasement d'une base complète lors de la synchronisation ;
- choix technologique définitif de synchronisation sans prototype.

---

# 38. Sujets encore ouverts

- synchronisation complète ;
- choix technique de base/réplication ;
- serveur local ou cloud optionnel ;
- sauvegarde et récupération ;
- sécurité des données ;
- fiscalité et conformité des factures au Cameroun ;
- licences et abonnements ;
- futur Light ;
- maquettes et ergonomie finales ;
- modèle de données technique ;
- API et architecture logicielle ;
- stratégie de déploiement ;
- notifications ;
- rapports et exports ;
- langues ;
- détail final des salaires partagés et charges centrales ;
- Guide Expert ;
- scores fournisseur ;
- fidélité et segmentation client ;
- livraison ;
- code-barres et scan ;
- stations cuisine détaillées ;
- monitoring de température futur ;
- tests techniques et performances.

---

# 39. Point exact de reprise

Le prochain échange ne doit pas rouvrir les cinq métiers déjà fermés, sauf nouveau cas concret.

Deux voies pertinentes restent possibles :

1. reprendre **Synchronisation** comme chantier ouvert et approfondir un sous-problème précis ;
2. poursuivre **Achats/Commandes/Réceptions** en détaillant les écrans et règles du cycle complet, maintenant que les deux parcours Achat direct et Approvisionnement suivi sont décidés.

Dans tous les cas, la prochaine présentation doit commencer par :

- ce qui est déjà hérité ;
- ce qui reste réellement ouvert ;
- les décisions précises attendues.

---

# 40. Résumé des règles fondamentales

1. Simple, intuitif, rapide, clair, progressif et puissant.
2. Le terrain prime sur la perfection théorique.
3. L'utilisateur saisit les faits ; le système calcule.
4. Toute opération importante est traçable.
5. Une validation n'efface pas l'histoire.
6. Le stock résulte des mouvements.
7. Les comptes clients et fournisseurs résultent des mouvements.
8. Toute vente produit une facture numérique.
9. Le client anonyme reste traçable au niveau de la transaction.
10. Le lot est central dans l'approvisionnement.
11. La ligne d'approvisionnement relie produit, lot, fournisseur, quantité, prix et facture.
12. La quantité native achetée n'est jamais remplacée par une simple conversion.
13. Les conversions servent à exploiter le stock, pas à réécrire l'histoire.
14. Le même produit peut avoir plusieurs lots, fournisseurs et coûts.
15. Le même produit peut avoir des coûts différents selon le magasin.
16. Le propriétaire décide du prix de vente.
17. Le système calcule, explique, alerte et recommande.
18. Une méthode avancée ne doit pas être cachée, mais ne doit pas encombrer le Standard.
19. La configuration ciselée peut combiner toutes les capacités pertinentes puis être verrouillée.
20. Une variante jamais commercialisée n'existe pas.
21. Une variante épuisée existe à stock zéro.
22. Une donnée non maintenable ne doit pas être imposée.
23. Le statut À statuer précède toute perte définitive.
24. Une vérité physique non observable exige une confirmation humaine.
25. Aucun conflit de synchronisation n'est supprimé silencieusement.
26. Synchronisation reste ouverte jusqu'aux prototypes concluants.
27. Le présent fichier maître est le point de référence avant toute nouvelle décision.

---

*Fin du document maître cumulatif V5 au 19 novembre 2026.*

# ADDENDUM DE CONTINUITE - decisions prises apres la V5

Cet addendum complète le document maître V5. Les règles ci-dessous ont priorité lorsqu'elles précisent ou corrigent une formulation antérieure.

## A. Notifications et alertes - bloc verrouillé

- Une alerte ne disparaît pas parce qu'elle a été consultée.
- Le statut métier utile est centré sur : Active, En traitement, Traitée, avec validation lorsque nécessaire.
- Les niveaux visuels restent : Action immédiate, À traiter, À surveiller, Opportunité.
- Les alertes similaires peuvent être regroupées pour éviter la saturation.
- Les notifications système du téléphone sont réservées aux événements suffisamment importants.
- Le tableau de bord utilise des tuiles actionnables. Une alerte critique peut attirer l'attention avec une animation visuelle légère et ponctuelle, jamais permanente.
- Une alerte non traitée peut être rappelée ou monter de priorité selon ancienneté, montant, répétition et impact.

## B. Rapports, exports et imports structurés - bloc verrouillé

### B.1 Principe d'immuabilité

Les données opérationnelles validées sont immuables. Une correction produit un nouvel événement traçable, jamais un remplacement silencieux.

Données non modifiables par import Excel : ventes, paiements, factures validées, mouvements de stock, clôtures de caisse, retours validés, transferts, inventaires validés, pertes confirmées et journal d'audit.

### B.2 Trois mécanismes à ne pas confondre

1. Restauration de sauvegarde : reconstruit un environnement à partir d'une archive protégée.
2. Synchronisation : fusionne des événements légitimes venant d'une autre installation autorisée.
3. Import structuré : crée ou enrichit seulement des référentiels autorisés.

### B.3 Imports autorisés

Selon les permissions : catalogue, catégories, sous-catégories, variantes, marques, segments, formats/emballages, conditionnements, conversions, prix catalogue, clients, fournisseurs et éventuellement employés. Le stock initial peut être importé uniquement dans une procédure officielle d'initialisation.

### B.4 Export ciblé pour modification

Le propriétaire peut générer un fichier de modification portant uniquement sur le domaine choisi, par exemple :

- conditionnements et conversions uniquement ;
- prix catalogue uniquement ;
- variantes uniquement ;
- catégories/sous-catégories ;
- fournisseurs ;
- clients ;
- sélection personnalisée de plusieurs blocs.

Le fichier conserve les identifiants internes nécessaires pour reconnaître les objets existants. Le réimport affiche obligatoirement un aperçu : ajouts, modifications, éléments inchangés, erreurs et incohérences. L'utilisateur confirme avant application.

### B.5 Archivage et renommage

Un objet jamais utilisé peut être supprimé. Dès qu'il possède un historique métier, il est archivé/inactivé et ne disparaît jamais des anciennes traces.

Un renommage conserve le même identifiant interne, la nouvelle appellation, l'ancienne appellation et l'historique du changement. L'ancien nom peut rester un alias de recherche.

### B.6 Environnement Rapports & Exports

Familles prévues : Ventes, Finance/Rentabilité, Stocks, Achats/Approvisionnements, Clients, Fournisseurs, Caisses/Paiements, Employés/Activité, Incidents/Alertes, Lots/Traçabilité, rapports consolidés.

Filtres : entreprise/magasin, période, catégorie, produit, client, fournisseur, employé, moyen de paiement, lot, statut et autres dimensions pertinentes.

Niveaux : synthèse, détaillé, ligne par ligne, avec justificatifs lorsque permis.

Formats : Excel, PDF, CSV lorsque pertinent, partage numérique et impression.

Les rapports croisés combinent notamment Stock+Ventes, Ventes+Coûts+Charges, Produits+Fournisseurs, Employés+Caisses+Incidents, Lots+Ventes+Pertes.

Un rapport complet peut produire un classeur Excel multi-feuilles ou un PDF structuré.

Tout import et export est journalisé.

## C. Persistance, sauvegarde et restauration - socle fonctionnel verrouillé, distant encore ouvert

### C.1 Persistance automatique

Toute opération validée est immédiatement persistée localement. Aucun bouton Sauvegarder n'est nécessaire pour protéger une vente, un paiement, une réception ou un autre événement validé.

### C.2 Brouillons

Les opérations longues non validées peuvent être enregistrées automatiquement comme brouillons récupérables. Un brouillon n'a aucun impact métier tant qu'il n'est pas validé.

### C.3 Points de restauration

L'application crée des points de restauration/versionnements automatiques et peut proposer un bouton manuel de création de point de restauration. Plusieurs générations peuvent être conservées selon une politique configurable.

### C.4 Archive portable

Une archive portable chiffrée, par exemple .cmbak, peut être exportée vers une clé USB, un ordinateur, une messagerie ou un stockage choisi par le propriétaire. L'archive produite au moment de l'export inclut toutes les opérations validées jusque-là grâce à la base active et au journal local.

Deux types peuvent être proposés : sauvegarde Données et sauvegarde Complète avec pièces jointes.

### C.5 Accès et récupération

Le propriétaire utilise son authentification pour autoriser la restauration. Une clé de récupération indépendante est générée et doit être conservée hors de l'appareil. Elle permet de définir un nouveau secret d'accès, pas de révéler l'ancien mot de passe.

La restauration doit pouvoir fonctionner hors ligne sur un nouvel appareil.

La sauvegarde Android/Google peut exister comme couche facultative supplémentaire, jamais comme unique stratégie métier.

### C.6 Ouvert

La sauvegarde distante automatique reste à traiter avec le chantier Synchronisation. Les choix cryptographiques définitifs seront confirmés dans l'architecture technique. Fonctionnellement, chiffrement fort, contrôle d'intégrité, mot de passe jamais stocké en clair et clé de récupération indépendante sont requis.

## D. Authentification et sécurité des utilisateurs - bloc verrouillé

- Les rôles et permissions antérieurement définis restent la référence. Ce bloc ne les remplace pas.
- Chaque employé possède une fiche complète et un identifiant de connexion personnel.
- L'employé crée lui-même son PIN. Le propriétaire ne peut jamais lire le PIN d'un employé.
- L'utilisateur est responsable des opérations réalisées depuis son compte. Les utilisateurs ne doivent pas partager leurs secrets.
- Le propriétaire utilise toujours son propre compte lorsqu'il effectue une opération.
- Biométrie facultative après authentification initiale si l'appareil la supporte.
- PIN redemandé périodiquement et pour les opérations sensibles selon la configuration.
- Verrouillage de l'appareil entraîne le verrouillage de l'application. Un court passage en arrière-plan peut conserver une session selon un délai configurable.
- Tentatives répétées : temporisation, journalisation et alerte au propriétaire. Aucun blocage définitif dangereux après quelques erreurs.
- Le propriétaire peut réinitialiser l'accès d'un employé sans connaître son ancien ou nouveau PIN.
- Réinitialisation distante possible par demande QR/code et autorisation signée, liée à l'utilisateur et à la demande, à usage unique et durée courte.
- Un utilisateur ayant déjà produit des événements métier n'est jamais supprimé : son compte est désactivé/inactif. Suppression réelle uniquement si aucune trace métier n'existe.

## E. Fiscalité - hors périmètre fonctionnel V1

- Pas de calcul automatique d'impôt, régime fiscal, TVA, déclaration fiscale ou transmission administrative dans la V1.
- Taxes, impôts et redevances réellement payés peuvent être enregistrés comme charges/dépenses d'exploitation.
- Les factures numériques commerciales restent générées comme prévu, sans prétendre constituer automatiquement une facture fiscalisée ou certifiée pour toutes les obligations camerounaises.

## F. Licences, activations et application Administrateur - architecture fonctionnelle verrouillée à ce stade

### F.1 Deux applications

1. Application Client : contient dès l'installation toutes les capacités métiers prévues.
2. Application Administrateur : outil de Herbert/équipe pour clients, licences, activations, configurations personnalisées, historique commercial et éléments de facturation.

### F.2 Modules présents, droits verrouillés

Les cinq métiers sont présents dans le Client. Une licence signée déverrouille les droits achetés. Aucune installation d'un nouveau module n'est nécessaire.

Les droits sont cumulatifs. Une nouvelle licence ajoute des métiers ou capacités sans supprimer les licences déjà actives.

### F.3 Licence versus activation

Licence = droit commercial acheté.

Activation = utilisation d'un droit de licence sur une installation.

Le suivi administrateur doit prioritairement présenter : client, métier, quantité de licences achetées, activations consommées/disponibles, dates, historique commercial. Il n'est pas nécessaire de collecter la marque ou le modèle précis de l'appareil.

Un client peut acheter plusieurs licences du même métier pour plusieurs installations, ou plusieurs licences de métiers différents.

Les rôles/profils dans une même installation ne consomment pas de licences supplémentaires.

### F.4 Durée

Licence annuelle = offre par défaut décidée à ce stade.

L'outil Administrateur doit néanmoins pouvoir gérer : essai, mensuelle, trimestrielle, annuelle, permanente ou durée personnalisée afin de préserver la flexibilité commerciale.

### F.5 Essai

L'essai est lui-même une licence signée, cible actuelle 30 jours. Une réinstallation ne redémarre pas automatiquement un nouvel essai : elle récupère la période restante. L'Administrateur conserve l'historique d'essai du client.

Un fichier caché local n'est pas la fondation du système d'essai. L'identité commerciale et les activations constituent la protection principale ; les signaux appareil restent complémentaires.

### F.6 Activation hors ligne

Flux prévu : Application Client génère une demande QR/code ; Application Administrateur la lit et génère une licence/activation signée ; le Client importe/scanne la réponse et vérifie la signature.

La capacité à créer/sign­er des licences ne réside jamais dans l'Application Client.

### F.7 Configuration Expert

L'application Client contient déjà les capacités Expert. La licence peut porter un droit : Configuration Expert autorisée Oui/Non.

Si non autorisée, les capacités de construction avancée restent invisibles/verrouillées.

Si autorisée, les commandes d'ajout, personnalisation et réglage approfondi sont révélées selon les permissions.

Une licence Expert achetée plus tard ajoute ce droit sans remplacer les licences métier.

Si le droit Expert expire, la configuration déjà déployée continue de fonctionner ; seules les modifications avancées sont bloquées jusqu'au renouvellement.

### F.8 Configuration ciselée

Une configuration personnalisée peut être vendue comme produit/service, recevoir une référence et une version, être distribuée, déployée et verrouillée. Elle peut combiner des capacités du Standard et de l'Expert. Une modification future crée une nouvelle version/historique.

### F.9 Expiration

L'expiration d'une licence ne supprime aucune donnée. Consultation, export, sauvegarde et renouvellement restent possibles. Les nouvelles opérations métier dépendant de la licence expirée sont bloquées jusqu'au renouvellement.

### F.10 Perte ou changement d'installation

L'Administrateur peut révoquer/réinitialiser une activation et libérer un droit sans obliger le client à racheter la licence. Toute opération est journalisée.

Une limitation inhérente au 100 % hors ligne est qu'un ancien appareil définitivement déconnecté ne peut pas être révoqué à distance immédiatement ; les licences temporaires/annuelles limitent ce risque grâce à leur expiration.

## G. Standard, Expert et configuration ciselée - formulation finale actuelle

### Standard

Mode normal d'exploitation. Riche mais épuré, intuitif, rapide, clair et progressif.

### Expert

Même moteur et mêmes données, mais capacités de construction et de personnalisation visibles : ajouter fonctions/détails, activer des mécanismes, choisir méthodes, configurer permissions, règles, alertes et parcours.

### Configuration ciselée

Résultat enregistré après sélection des fonctions adaptées à un établissement. Une fois verrouillée, les contrôles de construction disparaissent pour l'exploitation quotidienne. Le propriétaire/administrateur autorisé peut déverrouiller, modifier et reverrouiller. L'historique est conservé.

### Light

Sujet futur séparé. Il pourrait devenir une déclinaison très simplifiée ou une offre/app distincte. Il ne doit pas appauvrir le produit principal en cours de conception.

## H. Synchronisation - statut volontairement ouvert

Le chantier Synchronisation reste critique, partiellement défini et non verrouillé. Les décisions provisoires du document maître V5 restent valides comme base : offline-first, point central magasin, événements/mouvements, Wi-Fi local comme candidat principal, canaux secondaires, fichiers incrementaux sécurisés, conflits jamais supprimés silencieusement, stock distant indicatif si ancien, transferts intermagasins tracés.

La synchronisation doit être enrichie par itérations et prototypes avant verrouillage technique.

## I. Règle d'orientation pour la suite

Les cinq métiers V1, catalogue, lots, clients, fournisseurs, stock, coûts, rôles, alertes, notifications, imports/exports, licences, sécurité utilisateur et principes de sauvegarde sont suffisamment définis au niveau conceptuel pour avancer vers la mise en forme concrète.

Les grands chantiers restant réellement ouverts sont principalement :

1. Synchronisation et communication locale/distante ;
2. Sauvegarde distante, liée à Synchronisation ;
3. Architecture technique et modèle de données ;
4. UX/UI détaillée : arborescence, navigation, écrans, boîtes de dialogue, états vides, erreurs et parcours ;
5. Déploiement, mises à jour, migrations et reprise après incident ;
6. Guide Expert et éventuel produit Light ultérieurement.


# ADDENDUM V7 - DECISIONS D'ARCHITECTURE DE PARCOURS

- L'application doit etre concue par flux et non comme une collection de fiches independantes.
- Les trois flux structurants sont Marchandise, Argent et Confiance/Controle.
- Les actions contextuelles doivent reutiliser les informations deja connues et conduire directement a l'etape suivante.
- Achat direct et commande fournisseur suivie sont deux portes d'entree qui convergent vers Reception -> Controle -> Lot/Ligne d'approvisionnement -> Cout -> Stock.
- La vente classique conduit Produit/Variante -> Panier -> Prix reel -> Paiement -> Facture -> Mouvement stock -> Caisse/Compte client -> Audit.
- Les alertes doivent conduire directement vers leur traitement.
- Le Bar & Restaurant utilise un plan de salle graphique comme surface operationnelle lorsque le service a table est active.
- Tables et chaises sont manipulables visuellement selon permissions/configuration ; les tables peuvent etre groupees pour une seance/addition sans fusion destructive des objets physiques.
- Une seance reste ouverte et accepte des commandes successives jusqu'a l'addition finale.
- Les produits requiring preparation sont envoyes vers la station appropriee ; les produits ne necessitant pas de preparation evitent des etapes artificielles.
- Smartphone : parcours focalises et navigation compacte. Tablette : davantage de destinations visibles, navigation laterale, panneaux simultanes et exploitation reelle de l'espace.
- Le fichier `ARCHITECTURE_PARCOURS_NAVIGATION_BOUTIK_v1.md` devient la specification de parcours a utiliser avec le cahier des charges et le prompt multi-agents.


---
# Addendum cumulatif du 23 novembre 2026 : livraison de salle C5

## Statut de ce point de contrôle
Cet addendum distingue les exigences du produit, les sources implémentées et la validation sur appareil. Il ne rouvre ni la charte graphique ni les décisions fonctionnelles antérieures. Le socle v7 ci-dessus est conservé, avec son historique et ses décisions.

## Continuité des livraisons
- Corrections 1 et 2 : géométrie, rotation et transfert de chaise permanente conservés dans les sources.
- Corrections 3 et 4 : regroupement de tables entières, facture commune, capacité temporaire et prêt de place de séance conservés dans les sources ; schéma 19.
- Correction 5 : choix explicite personne seule / personne avec toutes ses consommations / lignes sélectionnées uniquement. Récapitulatif figé avant confirmation, motif, contrôle des révisions et journal.

## Comportements implémentés pour C5
La présence physique et le dossier financier sont séparés. Une personne seule peut changer de place sans ses consommations ; les lignes restantes demeurent visibles et réglables à l’origine. Un transfert de lignes ne déplace ni ne crée de personne. Une ligne est transférée en entier. Les lignes payées ou annulées ne bougent pas. Les prix, quantités, états et consommations de stock ne sont pas recalculés.

Les déplacements sont possibles vers une autre place de la même table ou vers une autre table. Une personne exige une destination libre de personne et de consommations. L’ajout de lignes à une place en cours exige une confirmation. Les changements entre additions de groupe différentes sont refusés ; une dissolution explicite du groupe est nécessaire dans cette version.

Ces protections sont décrites dans le rapport de livraison. Leur présence dans le code ne vaut pas validation ergonomique par Herbert.

## Preuves et limites
Version 0.3.5-SALLES-C5, code 57, schéma 19 inchangé. 94 tests ciblés distincts passent, dont 17 spécifiques à C5. La politique de déplacement de production passe 1 543 assertions JVM. Douze scénarios Android sont fournis, non exécutés. La compilation Android, SQLCipher sur appareil, le rendu et la recette tactile restent à effectuer. Aucun APK n’est fourni et l’application globale n’est pas déclarée terminée.

## Reprise suivante
Utiliser le ZIP cumulatif C5 comme base, lire delivery/correction5/RAPPORT_CORRECTION_5.md et les journaux de validation. Ne pas repartir d’une livraison antérieure et ne pas remplacer la charte. Les écarts de salle 6 à 8 restent ouverts. Le prochain travail doit respecter leur définition dans l’audit de salle existant, sans inventer leur contenu à partir de leur numéro.


---
# Addendum cumulatif du 23 novembre 2026 : livraison de salle C6

## État de reprise
Dernière base cumulative : 0.3.6-SALLES-C6, code 58, schéma commerce 20. Les corrections 1 à 5 et la charte existante sont conservées. Lire delivery/correction6/RAPPORT_CORRECTION_6.md avant toute nouvelle modification. Les rapports précédents restent des états historiques, pas des instructions pour revenir à une ancienne base.

## Correction 6 implémentée
Règle par établissement et produit/variante : nécessite ou non une préparation, avec station compatible. Stations proposées : service direct, cuisine, bar/cocktails, grill et pâtisserie ; noms personnalisables et stations supplémentaires possibles. La commande affiche automatiquement sa destination et conserve l’instantané de la règle et de la station.
Aucune règle produit n’est inventée à partir d’un nom ou d’une catégorie. La configuration initiale reste explicite. Un produit non configuré ne peut pas recevoir une nouvelle commande de service ; le profil autorisé peut le configurer depuis le parcours.
Le service direct ne passe pas par une préparation artificielle. Les produits préparés suivent leurs étapes ; le bouton Servir la place ne peut plus simuler les étapes manquantes. Les commandes historiques restent inchangées.

## Validation exacte
123 tests ciblés distincts ont un résultat réussi : 29 C6 et 94 de non-régression, avec reprise segmentée des tests non terminés par limite de temps. La politique de production de préparation passe 96 assertions JVM. Quinze scénarios Android sont fournis mais non exécutés. Le contrôle lexical des délimiteurs n’est pas une compilation Kotlin. Aucun APK ni validation SQLCipher ou appareil n’est revendiqué.

## Limites et reprise suivante
La livraison ne comprend pas de routage vers imprimante ou écran distant, ni d’import massif des règles. Les écarts 7 et 8 restent ouverts. Reprendre leur définition exacte dans l’audit de salle ; ne pas inventer leur contenu à partir de leur numéro. Herbert effectue les compilations et la recette, puis les écarts constatés sont corrigés sans altérer les éléments validés.


---
# Addendum cumulatif B1/B2

# Point de contrôle B1/B2
- Sources : 0.4.0-AUDIT-B12, code 60, schéma 21 ; base cumulative C6 conservée.
- Rapport actif : delivery/audit_b12/RAPPORT_BLOCS_1_2.md.
- Maître actif : delivery/audit_b12/BoutiK_Document_Maitre_v10_B12.md.
- 84 tests distincts réussis ; 34 assertions Java incluses ; 12 scénarios Android non exécutés.
- Compilation Android/recette non validées. Aucun APK. Suite globale non entièrement verte.
- Paiements historiques : rapprochement explicite après vérification des corrections manuelles.
- Ne pas changer la devise comptable sans projet de migration des montants.
- Suite : recette B12 et revue des empreintes, puis blocs 3 à 6. Aucun pourcentage global certifié.

Décisions : paiement d’approvisionnement et trésorerie atomiques ; avances fournisseurs sans dette ; devise comptable protégée ; nouvelles factures avec devise figée ; aucune réécriture historique ; rapprochement explicite ; Fournisseurs composé ; file de lectures ; actions contextuelles client/fournisseur/produit/lot ; brouillons chiffrés isolés par acteur/magasin, reprise sans réutilisation silencieuse du taux. La charte et C1 à C6 sont conservés.


---
# Addendum cumulatif B3/B4

# Point de contrôle cumulatif B34

- Base : B12, version 0.4.0, code 60, schéma 21.
- Sources actuelles : 0.4.2-AUDIT-B34, code 62, schéma 22.
- Rapport actif : delivery/audit_b34/RAPPORT_BLOCS_3_4.md.
- Maître actif : delivery/audit_b34/BoutiK_Document_Maitre_v11_B34.md.
- B3 : charges prévues, échéances, dépenses réelles, paiements partiels, annulation/remboursement, profil de facture verrouillable et instantané textuel/modèle.
- B4 : extensions de référentiels par boutique, documents originaux chiffrés et sauvegardés, pays/monnaies runtime, ressources de langue.
- Réserve bloquant la clôture complète B4 : anglais partiel, 151/587 libellés statiques traduits, formulaires/messages/exports encore partiellement français.
- 140 tests ciblés distincts réussis ; 8 662 + 34 assertions Java incluses, pas ajoutées au total.
- 14 nouveaux scénarios Android fournis non exécutés. Compilation bloquée avant compilation ; aucun APK.
- Conserver les réserves B12 et les alertes historiques de non-régression. Ne pas remplacer les empreintes anciennes pour masquer un changement.
- Les logos/palettes de factures ne sont pas figés binairement ; seuls modèle et champs textuels le sont pour les nouvelles factures avec profil publié.
- Les charges communes sont constatées une seule fois puis ventilées explicitement, jamais dupliquées automatiquement.
- Ne pas revenir à C6/B12 pour la suite sans réappliquer les changements B34. Pas de pourcentage global certifié.

## Décisions ajoutées
- Prévision, constat de dépense et paiement sont trois objets distincts.
- Le paiement ne crée pas une deuxième charge ; une annulation payée exige le constat réel du remboursement.
- Une facture publiée garde son modèle et les champs textuels du profil. Le déverrouillage est réservé au propriétaire et journalisé.
- Les documents PDF/TXT/CSV originaux sont copiés dans la base chiffrée en blocs bornés et vérifiés par SHA-256.
- Les choix de catalogue sont des suggestions propres à la boutique, pas des conversions imposées.
- La langue est un réglage d’interface indépendant du pays et de la monnaie comptable.
- La traduction anglaise n’est pas terminée. Ne pas déclarer B4 clos avant couverture complète et recette.

Les exigences précédentes restent conservées ; cet addendum ne supprime pas les réserves antérieures. Lire le rapport B34 pour les chemins d’accès, preuves et limites.


---
# Addendum cumulatif B5/B6

# Point de contrôle cumulatif B56

- Version active : **0.4.4-AUDIT-B56**, code **64**, schéma commerce **22** inchangé.
- Base cumulative : ZIP B34 livré, avec acquis B12 et C1 à C6 conservés.
- Rapport actif : delivery/audit_b56/RAPPORT_BLOCS_5_6.md.
- Audit consolidé : delivery/audit_b56/AUDIT_BOUTIK_COMPLET.md.
- Maître actif : delivery/audit_b56/BoutiK_Document_Maitre_v12_B56.md.
- Bloc 5 intégré : caméra de salle 25–300 %, pan/directions, centrage, liste accessible paginée, position sans glisser, panneaux sensibles à hauteur et police.
- Bloc 6 intégré : brouillon de profil de facture conservé par session, révision initiale protégée, confirmation avant abandon, nettoyage ciblé du cache de documents, qualification reproductible et preuves.
- Suite finale : **620 tests, 582 réussis, 0 échec, 0 erreur, 38 ignorés**. Les 36 tests SQLCipher et 2 AST ignorés ne valent pas validation.
- 29 646 assertions Java de viewport incluses dans les tests, pas ajoutées au total.
- Contrôles lexicaux : 138 Kotlin ; XML : 60. Pas une compilation Android.
- Compilation/lint/instrumentation et recette appareil non validés ; aucun APK. Statut release NOT_CERTIFIED_ANDROID.
- Réserve B4 toujours ouverte : anglais partiel, 151/587 libellés statiques traduits dans la remise B34. Pas de conformité globale à 100 %.
- Ne pas réécrire les anciennes empreintes ; les registres B56 documentent uniquement les différences héritées de B34 et les tests les vérifient exactement.
- Prochaine étape : compiler ce ZIP exact, exécuter la recette Android et corriger ses anomalies ; ne pas revenir à une ancienne base.

## Décisions verrouillées
- La caméra de salle ne modifie jamais les coordonnées métier. Les opérations utilisent les callbacks existants et leurs contrôles.
- La liste accessible est l’alternative aux petites cibles ; aucune conformité tactile globale n’est déduite d’un contrôle lexical.
- Le brouillon de profil de facture conserve sa révision de départ et ne doit pas être écrasé par une lecture en arrière-plan.
- Le nettoyage des documents ne concerne que les copies temporaires exports/documents, pas les originaux chiffrés.
- Les tests ignorés restent bloquants pour leur porte de qualification ; ils ne sont pas assimilés à des succès.
- La livraison de sources n’est pas une certification Android ni une clôture de l’anglais complet B4.

Les exigences et décisions antérieures restent conservées. Lire le rapport B56 et la recette avant installation sur données réelles.
