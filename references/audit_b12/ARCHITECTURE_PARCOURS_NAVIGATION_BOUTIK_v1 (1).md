# BoutiK — Architecture des parcours, navigation, menus et connexions fonctionnelles

**Version :** 1.0  
**Statut :** spécification de construction UX/navigation active  
**Objet :** traduire le cahier des charges fonctionnel en parcours concrets, boutons, menus et transitions d'écran.  
**Principe :** ne pas créer une collection de fiches indépendantes. Chaque écran doit être connecté au flux réel de la marchandise, de l'argent et du contrôle.

---

# 1. Les trois flux qui structurent toute l'application

## 1.1 Flux Marchandise

```text
BESOIN / REAPPROVISIONNEMENT
        |
        v
+-------------------------------+
| ACHAT DIRECT OU COMMANDE      |
+-------------------------------+
   |                         |
   | Achat deja effectue     | Commande a suivre
   v                         v
SAISIE ACHAT            COMMANDE FOURNISSEUR
   |                         |
   |                         v
   |                    CONFIRMATION
   |                         |
   |                         v
   |                    EXPEDITION / TRANSIT
   |                         |
   +-----------+-------------+
               v
           RECEPTION
               |
               v
            CONTROLE
               |
               +---- ecart / dommage ----> A STATUER
               |
               v
      LOT + LIGNE APPROVISIONNEMENT
               |
               v
       ATTRIBUTION DES COUTS
               |
               v
        COUT RENDU MAGASIN
               |
               v
          STOCK DISPONIBLE
       /       |        \
      /        |         \
     v         v          v
RESERVATION  TRANSFERT   VENTE
               |          |
               v          v
           SOUS-LOT   SORTIE STOCK
                          |
                          v
                       CLIENT
                          |
                    retour eventuel
                          |
                          v
                 RETOUR / A STATUER
```

## 1.2 Flux Argent

```text
COMMANDE / ACHAT
      |
      v
FACTURE FOURNISSEUR
      |
      +--> ACOMPTE / PAIEMENT PARTIEL / SOLDE
      |                 |
      |                 v
      |          COMPTE FOURNISSEUR
      |
      v
COUT ACHAT + FRAIS DIRECTS
      |
      v
COUT RENDU MAGASIN
      |
      v
VENTE --> PRIX NEGOCIE --> FACTURE CLIENT
                              |
                              v
                 ESPECES / MOBILE MONEY / CREDIT
                              |
                              v
                         ENCAISSEMENT
                              |
                              v
                  CAISSE / COMPTE CLIENT
                              |
                              v
                 MARGE / RESULTAT ESTIME
                              |
                              v
                    TABLEAUX DE BORD
```

## 1.3 Flux Confiance / Controle

```text
UTILISATEUR IDENTIFIE
      |
      v
ACTION / EVENEMENT
      |
      +--> AUDIT : qui / quoi / quand / ou / pourquoi
      |
      +--> JUSTIFICATIF si pertinent
      |
      +--> ALERTE si anomalie / opportunite
      |
      +--> A STATUER si realite incertaine
      |          |
      |          v
      |    DECISION HUMAINE
      |          |
      |          +--> reintegrer
      |          +--> reclasser
      |          +--> retourner
      |          +--> perte confirmee
      |
      v
DASHBOARD / RAPPORTS / HISTORIQUE
```

---

# 2. Architecture de navigation globale

## 2.1 Regle

Le menu n'est pas une liste fixe. Il est construit a partir de :

`Role + Permissions + Metier(s) actif(s) + Etablissement + Configuration ciselee`

## 2.2 Destinations de niveau 1

Noyau transversal :

1. **Accueil** — tableau de bord personnel ;
2. **Activite principale** — Vente/Caisse, Salle, etc. selon le role et le metier ;
3. **Produits / Catalogue** ;
4. **Stock** ;
5. **Achats** ;
6. **Clients** ;
7. **Fournisseurs** ;
8. **Rapports** ;
9. **Alertes / A traiter** ;
10. **Administration / Parametres** selon permissions.

Le smartphone doit n'exposer directement que les destinations prioritaires ; les autres sont dans `Plus` ou dans le menu contextuel. La tablette peut afficher davantage de destinations directement dans un rail lateral.

## 2.3 Navigation par role

### Proprietaire

Accueil decisionnel → Alertes → Ventes → Stock → Achats → Clients → Fournisseurs → Rapports → Employes/Permissions → Parametres/Configuration.

### Gerant

Accueil operationnel → Achats/Receptions → Stock → Transferts → Fournisseurs → Caisses → Incidents → Catalogue selon permissions.

### Vendeur/Caissier

Ma journee → Vendre → Ma caisse → Mes ventes → Retours → Reservations autorisees → Produits disponibles.

### Serveur Bar/Restaurant

Salle → Tables/Commandes → Commandes en cours → Service → Encaissement selon permission.

### Cuisinier

Commandes cuisine → A preparer → En preparation → Pret → Historique pertinent.

---

# 3. Parcours achat et reception — boutons et ecrans

## 3.1 Ecran ACHATS — Dashboard

KPI : achats jour/mois, commandes ouvertes, livraisons attendues, montant deja paye, dette fournisseur, incidents de reception.

Actions principales :

- `+ Nouvel achat`
- `+ Nouvelle commande fournisseur`
- `Recevoir une commande`
- `Lots`
- `Fournisseurs`
- `A statuer`

## 3.2 Bouton `+ Nouvel achat`

Utilise lorsque la marchandise est deja achetee/reçue ou que le commerce veut une saisie rapide.

```text
+ Nouvel achat
    |
    v
Choisir fournisseur
    |
    v
Choisir : Lot existant / + Nouveau lot
    |
    v
Ajouter articles
    |
    +--> produit existant -> variante -> quantite native -> conditionnement -> prix
    |
    +--> + Nouveau produit -> creation catalogue -> retour automatique a l'achat
    |
    v
Paiement : rien / partiel / total
    |
    v
Frais lies a l'achat
    |
    v
Marchandise deja recue ?
    |
   OUI
    |
    v
CONTROLE RECEPTION
    |
    v
VALIDER
    |
    +--> ligne(s) d'approvisionnement
    +--> reception
    +--> mouvement(s) stock +
    +--> dette/paiement fournisseur
    +--> cout rendu
    +--> audit
```

Le mode Standard demande des frais globaux si le commerçant veut aller vite. `Ajouter des details` permet de separer transport, manutention, assurance, douane, etc.

## 3.3 Bouton `+ Nouvelle commande fournisseur`

```text
NOUVELLE COMMANDE
  -> Fournisseur
  -> Lot existant / Nouveau lot
  -> Produits / quantites / conditionnements / prix prevus
  -> Date de livraison prevue
  -> Acompte eventuel
  -> Documents
  -> VALIDER COMMANDE
  -> statut Commandee
  -> confirmation fournisseur
  -> expedition
  -> transit
  -> reception partielle ou complete
  -> controle
  -> cloture
```

A chaque etape conserver : Commande / Confirmee / Expediee / Recue / Acceptee. Ne jamais ecraser une quantite precedente.

## 3.4 Ecran `Recevoir une commande`

Depuis Achat Dashboard ou directement depuis une commande ouverte.

Comparer visuellement :

- commande ;
- confirmation fournisseur ;
- expedition ;
- reception physique ;
- acceptation ;
- manquants ;
- endommages ;
- A statuer.

Boutons : `Tout conforme`, `Saisir les ecarts`, `Ajouter photo/document`, `Placer a statuer`, `Valider la reception`.

---

# 4. Parcours stock

## 4.1 Dashboard Stock

Afficher : valeur, disponible, reserve, en transfert, a statuer, ruptures, faible stock, derniers inventaires.

Actions :

- `Voir stock`
- `Inventaire`
- `Transferer`
- `Mouvements`
- `A statuer`
- `Lots / Origine`

## 4.2 Fiche produit stock

Tabs/panneaux : Disponibilite | Variantes | Lots/Origines | Mouvements | Prix | Documents.

Sur tablette paysage : liste produits a gauche, fiche produit au centre, panneau stock/origine/actions a droite lorsque pertinent.

## 4.3 Transfert

```text
Selection produit(s)
  -> Magasin source
  -> Destination
  -> Quantites
  -> Frais prevus/eventuels
  -> Expedier
  -> Stock source : En transfert
  -> Sous-lot cree
  -> Reception destination
  -> Comparaison envoye/recu
  -> Cout destination mis a jour
```

---

# 5. Parcours vente transversal

## 5.1 Vente commerce classique

```text
VENDRE
  -> Recherche/scan/catalogue
  -> Produit/variante
  -> Quantite / conditionnement
  -> Ajouter au panier
  -> prix reference
  -> ajuster prix unitaire / ligne / groupe / panier si autorise
  -> client anonyme ou identifie
  -> reservation/credit si pertinent
  -> PAYER
  -> modes de paiement
  -> VALIDER
  -> facture numerique
  -> mouvement stock -
  -> paiement/caisse
  -> mouvement compte client si besoin
  -> audit
```

Sur smartphone : catalogue plein ecran + panier accessible par bouton/bottom sheet.

Sur tablette paysage : catalogue/recherche a gauche ou centre, panier persistant a droite.

## 5.2 Retour client

Depuis facture, vente, compte client ou menu Retours : choisir lignes, quantites, motif et destination physique. Le retour peut reintegrer, placer en quarantaine/A statuer ou devenir autre mouvement selon decision.

---

# 6. Bar & Restaurant — parcours visuel specifique

Le Bar & Restaurant ne doit pas etre force dans la caisse standard. Le **plan de salle est un espace de vente operationnel** lorsque le service a table est active.

## 6.1 Entree principale Serveur

`Salle` est la destination primaire.

La salle affiche graphiquement :

- zones ;
- vraies tables ;
- chaises ;
- numero de table ;
- numero/place de chaise lorsque le mode individuel l'utilise ;
- etat de la table par code visuel + texte/icone ;
- nombre actuel de clients ;
- alertes et temps d'attente.

## 6.2 Editeur graphique de salle

Mode configuration autorise :

- `+ Table`
- `+ Zone`
- deplacer table par drag ;
- redimensionner/reconfigurer capacite ;
- ajouter/retirer/deplacer chaises ;
- numeroter/nommer ;
- enregistrer le plan.

La modification temporaire d'une seance ne change pas necessairement le plan permanent.

## 6.3 Installer des clients

```text
Tap table libre
 -> INSTALLER CLIENTS
 -> nombre de personnes
 -> mode : Groupe / Individuel / Hybride selon configuration
 -> demarrer la seance
 -> chronometre arrivee
```

## 6.4 Commande depuis la table

```text
Tap table occupee
 -> panneau/table active
 -> + Ajouter commande
 -> menu produits
 -> selection lignes
 -> affectation : Table entiere / Place-Chaise / Groupe
 -> envoyer
 -> boissons : servies ou circuit simple
 -> produits a preparer : cuisine/station
 -> additions restent ouvertes
```

La commande est cumulative : les ajouts successifs alimentent la meme seance jusqu'a cloture.

## 6.5 Groupement graphique de tables / places

En mode autorise :

1. `Grouper` ;
2. selection visuelle de deux ou plusieurs tables/places ;
3. apercu du groupe ;
4. confirmer.

Effet : creation d'une relation de groupe de seance/addition, sans fusion destructrice des tables physiques.

Le systeme doit permettre de degrouper avec regles de repartition explicites.

## 6.6 Deplacer une place/personne

Drag ou action `Deplacer` : choisir destination. Si consommations existantes, demander :

- personne + consommations ;
- personne uniquement ;
- choisir les lignes a transferer.

Tout reste audite.

## 6.7 Addition et paiement

Depuis table/groupe :

- `Voir addition`
- `Paiement groupe`
- `Paiement par place`
- `Selectionner articles`
- `Paiement mixte`

La facture n'est finalisee qu'a la cloture/paiement, contrairement aux ventes immediates classiques.

## 6.8 Cuisine

Les produits `necessite preparation = Oui` generent une ligne vers la station configuree.

```text
Commande table
 -> Station Cuisine/Grill/Bar selon produit
 -> A preparer
 -> En preparation
 -> Pret
 -> Servi
 -> table mise a jour
```

Une boisson sans preparation ne doit pas artificiellement passer par la cuisine.

---

# 7. Clients et fournisseurs — ecrans connectes, pas fiches isolees

## Client

Dashboard fiche : solde, achats, paiements, credit, reservations, retours, historique.

Actions : `Nouvelle vente`, `Encaisser`, `Reservation`, `Retour`, `Releve`, `Voir factures`.

## Fournisseur

Dashboard fiche : note, achats, dette, avoir, commandes ouvertes, livraisons attendues, prix/couts, incidents.

Actions : `Nouvelle commande`, `Nouvel achat`, `Reception`, `Paiement`, `Retour`, `Releve`, `Produits fournis`.

Chaque action part du contexte de la fiche : ne pas redemander le fournisseur/client deja choisi.

---

# 8. Reglages de navigation et actions contextuelles

Regle : **ne jamais faire revenir l'utilisateur au menu global lorsqu'une action naturelle existe depuis le contexte courant**.

Exemples :

- Depuis fournisseur -> `Nouvelle commande` preselectionne ce fournisseur.
- Depuis produit -> `Nouvel approvisionnement` preselectionne ce produit.
- Depuis lot -> `Ajouter article` garde le lot actif.
- Depuis client -> `Nouvelle vente` preselectionne le client.
- Depuis alerte stock -> `Reapprovisionner` ouvre l'achat avec le produit preselectionne.
- Depuis facture -> `Retour` preselectionne les lignes vendues.
- Depuis table -> `Ajouter commande` conserve la seance/table/groupe.

Cette regle est essentielle a l'intuitivite et a la vitesse.

---

# 9. Menus smartphone et tablette

## Smartphone

Bottom navigation candidate selon role, maximum 4 a 5 destinations visibles, par exemple :

- Accueil
- Activite principale
- Stock/Produits selon role
- Alertes
- Plus

`Plus` expose destinations secondaires autorisees.

Les actions contextuelles ne sont pas dupliquees dans des menus profonds lorsqu'elles peuvent etre proposees dans l'ecran courant.

## Tablette portrait

Navigation rail permanente, contenu plus large, resume contextuel possible.

## Tablette paysage

Rail lateral + 2 ou 3 panneaux selon fonction. Les sous-menus imposes par le smartphone peuvent etre exposes directement dans un panneau secondaire/tableau de commande.

---

# 10. Regle de construction UX pour les agents de developpement

Avant de dessiner un ecran, l'agent doit repondre :

1. De quel flux cet ecran fait-il partie : Marchandise, Argent, Controle ?
2. D'ou arrive l'utilisateur ?
3. Quelle est son intention principale ?
4. Quelles donnees sont deja connues et ne doivent pas etre redemandees ?
5. Quelle action vient logiquement ensuite ?
6. Quel evenement metier est produit ?
7. Quelles autres parties de l'application sont mises a jour ?
8. Comment cette action se presente en Compact, Medium, Expanded ?
9. Quel risque d'erreur existe ?
10. Comment revenir ou annuler sans perdre de donnee valide ?

Un ecran qui n'a pas de connexion claire avec le flux global doit etre remis en question.

---

# 11. Definition of Done navigation/parcours

La navigation est acceptable seulement si :

- toutes les grandes operations disposent d'un chemin court ;
- les actions contextuelles reutilisent les informations connues ;
- aucun objet metier central n'est traite comme une fiche isolee ;
- smartphone et tablette partagent la logique sans partager aveuglement le layout ;
- le Bar & Restaurant possede une vraie salle graphique ;
- l'achat direct et la commande suivie sont distincts mais convergent sur reception/lot/stock ;
- le stock ne peut etre modifie directement ;
- les comptes clients/fournisseurs restent issus des mouvements ;
- les alertes conduisent directement a l'action corrective ;
- chaque evenement critique est audite ;
- les retours/arrieres sont previsibles ;
- les etats de chargement, vide, erreur et hors ligne sont definis.

