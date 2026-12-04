# Registre des décisions actives - v6.2

**Projet :** Plateforme de gestion multi-commerce pour le Cameroun  
**Date :** 20 novembre 2026  
**Portée :** uniquement les décisions encore en vigueur  
**Total :** 69 décisions actives  

Les entrées historiques marquées `ECARTEE` ou `REMPLACEE` ont été retirées de ce registre. Les exclusions `HORS_V1` sont conservées parce qu’elles définissent toujours le périmètre actuel.

## Statuts présents

- **ARBITRAGE_REQUIS** (1) : décision du propriétaire nécessaire pour franchir un gate.
- **OUVERTE_NON_BLOQUANTE** (6) : travail restant qui n’arrête pas les autres chantiers.
- **PROVISOIRE** (1) : base de travail en vigueur jusqu’au résultat d’un prototype.
- **HORS_V1** (2) : règle actuelle d’exclusion du périmètre V1.
- **VERROUILLEE** (59) : décision acquise et applicable.

## ARBITRAGE_REQUIS (1)

| ID | Domaine | Décision | Provenance | Notes |
|---|---|---|---|---|
| UX-001 | UX | Direction visuelle finale non validée après les prototypes CP1; la production visuelle complète est suspendue. | CP1 Remise autonome; Prompt v2 §25.5 | Choisir une direction complète, un hybride précisément décrit ou une nouvelle itération ciblée. |

## OUVERTE_NON_BLOQUANTE (6)

| ID | Domaine | Décision | Provenance | Notes |
|---|---|---|---|---|
| SCP-002 | Périmètre | Le produit Light est un sujet futur séparé et ne doit pas appauvrir le produit principal. | Master v6 §§7.4,G | Pas nécessaire pour continuer la V1. |
| SYN-002 | Synchronisation | Choisir après prototypes le point central, les canaux, le protocole .csync, la réplication et le distant. | Master v6 §§36,H | Ne bloque pas le reste du domaine. |
| BKP-002 | Sauvegarde | Sauvegarde distante automatique et choix cryptographiques finaux à traiter avec la synchronisation. | Master v6 addendum C.6 | Le besoin fonctionnel de chiffrement/intégrité est fixé. |
| TEC-001 | Architecture | Modèle de données final, API, architecture logicielle, déploiement, migrations et reprise après incident restent à produire/valider. | Master v6 §I; Dossier technique v1 | Peut avancer en spécifications avant choix UX. |
| LNG-001 | Langues | Architecture internationalisable dès le code; langues additionnelles à arbitrer ultérieurement. | Prompt actif §5; Master actif §38.2 | Ne bloque pas le français V1. |
| EXT-001 | Extensions | Guide Expert, scores fournisseur, fidélité/segmentation, livraison, code-barres/scan, stations cuisine et monitoring température sont différés. | Master actif §38.2 | Backlog, pas décisions V1 bloquantes. |

## PROVISOIRE (1)

| ID | Domaine | Décision | Provenance | Notes |
|---|---|---|---|---|
| SYN-001 | Synchronisation | Architecture offline-first, journal d’événements, outbox, identifiants uniques, idempotence et conflits non supprimés silencieusement. | Master v6 §36; Prompt v2 §7 | Socle stable; technologie finale ouverte. |

## HORS_V1 (2)

| ID | Domaine | Décision | Provenance | Notes |
|---|---|---|---|---|
| TAX-001 | Fiscalité | Pas de calcul automatique d’impôt, TVA, régime, déclaration ou transmission administrative en V1. | Master v6 addendum E; Prompt v2 §7 | Taxes réellement payées enregistrables comme charges. |
| TAX-002 | Fiscalité | Les factures commerciales V1 ne prétendent pas être fiscalisées/certifiées pour toutes les obligations camerounaises. | Master v6 addendum E | Corrige l’option TTC du PDF pour la V1. |

## VERROUILLEE (59)

| ID | Domaine | Décision | Provenance | Notes |
|---|---|---|---|---|
| DOC-001 | Gouvernance | Le document maître consolidé le plus récent prévaut; une correction datée prévaut sur une formulation ancienne. | Prompt v2 §1; Master v6 §1 | La v6.2 ne contient que les décisions encore en vigueur. |
| DOC-002 | Gouvernance | Les documents sources restent intacts; les nouvelles décisions sont portées par un registre identifié, statué et sourcé. | Demande du 20-11-2026; Prompt v2 §1 | Registre actif fourni en Markdown, CSV et JSON. |
| DOC-003 | Gouvernance | Le dossier technique ne recopie plus le document maître; il le référence et ne contient que le cadrage technique. | Audit documentaire du 20-11-2026 | Élimine une duplication intégrale de 46 236 caractères. |
| DOC-004 | Gouvernance | Version documentaire courante: baseline fonctionnelle active v6.2, dossier technique v1.2, prompt d’exécution v2.2. | Audit documentaire du 20-11-2026 | Ces versions constituent le paquet opérationnel courant. |
| RUN-001 | Exécution | L’audit, le registre, l’architecture de l’information, la navigation et les spécifications peuvent avancer sans attendre si aucune question produit ne bloque. | Prompt v2 §§19,30 | Conception documentaire et prototypes de décision seulement. |
| RUN-002 | Exécution | Aucun code de production ni développement visuel massif avant validation de l’audit et des décisions réellement bloquantes. | Prompt v2 §8 et addendum §§25-26 | Les prototypes jetables de risque restent autorisés et clairement isolés. |
| RUN-003 | Exécution | Après livraison des six directions UX, arrêt obligatoire avant construction visuelle complète. | Prompt v2 §25.5 | Le propriétaire choisit une direction, un hybride précis ou demande une itération. |
| RUN-004 | Exécution | Le gate UX reste actif tant que la direction finale ou un hybride précis n’est pas validé. | CP1 Remise autonome; CP1 V2 Six nouvelles directions | Règle de processus; l’arbitrage lui-même est porté par UX-001. |
| VIS-001 | Vision | Produit simple en façade, puissant en profondeur, intuitif, rapide, clair, progressif et adapté au terrain camerounais. | Master v6 §2 | Le terrain et les données maintenables priment sur la perfection théorique. |
| VIS-002 | Vision | L’utilisateur saisit des faits; le système calcule coûts, soldes, marges, états, alertes et indicateurs. | Master v6 §2.9 | Principe transversal. |
| VIS-003 | Vision | Toute opération importante est traçable et une validation n’efface jamais l’histoire. | Master v6 §§2.8,11,40 | Les corrections créent des événements. |
| SCP-001 | Périmètre V1 | Cinq métiers V1: Bar & Restaurant, Quincaillerie, Mode & Shopping, Téléphonie & High-Tech, Alimentation & Supérette. | Master v6 §4 | Les autres familles sont reportées. |
| ORG-001 | Organisation | Hiérarchie: propriétaire -> entreprise -> établissements/entrepôts -> utilisateurs -> stocks et opérations. | Master v6 §5 | Vue globale et vue par établissement. |
| ORG-002 | Organisation | Chaque établissement possède un code unique de trois caractères utilisé dans les références internes. | Master v6 §§5-6 | Références générées automatiquement. |
| MOD-001 | Modes | Le Standard est riche mais épuré; l’Expert révèle les capacités de construction et de réglage. | Master v6 §7 et addendum G | Même moteur et mêmes données. |
| MOD-002 | Modes | Une configuration ciselée peut combiner les capacités utiles puis être verrouillée; les modifications restent historisées. | Master v6 §7.3 et addendum F.8/G | Le verrouillage est réversible par une personne autorisée. |
| USR-001 | Utilisateurs | Profils socle: Propriétaire, Gérant, Vendeur/Caissier, Employé, avec permissions personnalisables. | Master v6 §§8-10 | Les droits sensibles sont tracés. |
| USR-002 | Sécurité utilisateur | Identifiant personnel, PIN secret créé par l’employé, biométrie facultative, réauthentification sensible, temporisation et journalisation des échecs. | Master v6 addendum D | Un utilisateur historique est désactivé, pas supprimé. |
| AUD-001 | Audit | Journal permanent pour les opérations, changements de permissions, ajustements et décisions sensibles. | Master v6 §11 | Auteur, date, lieu, objet, motif et impact. |
| ALT-001 | Alertes | Statuts centrés sur Active, En traitement, Traitée; niveaux Action immédiate, À traiter, À surveiller, Opportunité. | Master v6 addendum A | Lecture seule ne clôt pas une alerte. |
| ALT-002 | Notifications | Notifications système réservées aux événements importants; regroupement et escalade possibles. | Master v6 addendum A | Règle active pour limiter le bruit et conserver la traçabilité. |
| DSH-001 | Tableau de bord | Tableau de bord propriétaire avec tuiles actionnables, vues globale/locale et alertes contextualisées. | Master v6 §§12-13; addendum A | Pas d’animation permanente. |
| SAL-001 | Vente | Recherche rapide, panier, prix catalogue de référence et décision finale du propriétaire. | Master v6 §14 | Le système recommande mais ne modifie pas automatiquement le prix. |
| SAL-002 | Facturation | Toute vente génère une facture numérique interne, y compris une vente anonyme. | Master v6 §15 | Partage numérique; fiscalisation non garantie en V1. |
| CSH-001 | Caisse | Ouverture, mouvements et clôture de caisse sont traçables; les écarts sont visibles et expliqués. | Master v6 §16 | Ne pas effacer les écarts. |
| CLI-001 | Clients | Trois situations: vente anonyme, client identifié, client identifié avec crédit autorisé. | Master v6 §17; échanges consolidés | L’identification n’accorde pas automatiquement le crédit. |
| CLI-002 | Clients | Le solde client résulte des achats, paiements, avances, avoirs, retours et ajustements tracés. | Master v6 §§17-18 | Aucune modification directe du solde. |
| CLI-003 | Clients | Réservation avec acompte exige un client identifié et réserve réellement le stock. | Master v6 §18 | Annulation et traitement de l’acompte restent tracés. |
| SUP-001 | Fournisseurs | La fiche fournisseur est un compte courant commercial: identité, produits, prix, factures, lots, paiements, avances, retours, avoirs et solde. | Master v6 §19; échanges consolidés | Solde calculé par mouvements. |
| BUY-001 | Achats | Deux parcours: achat direct et approvisionnement commandé/suivi. | Master v6 §20.1 | Le lot reste central dans les deux parcours. |
| BUY-002 | Achats | La quantité commandée, reçue, acceptée et refusée reste distincte. | Master v6 §20.3 | Les écarts ne sont pas écrasés. |
| CAT-001 | Catalogue | Hiérarchie d’interface: Catégorie -> Produit -> Variante -> Unité sérialisée facultative; le modèle est un attribut, pas un niveau obligatoire. | Master v6 §§21,33-34; échanges consolidés | Le lot est une origine économique séparée. |
| CAT-002 | Catalogue | Une variante jamais commercialisée n’est pas créée; une variante épuisée reste à stock zéro avec son historique. | Master v6 §33 | Règle définitive du zéro. |
| CAT-003 | Catalogue | Un produit existant est enrichi lors d’un nouvel approvisionnement au lieu d’être recréé. | Master v6 §§21-22; échanges consolidés | Matrice de variantes pour saisie rapide. |
| CAT-004 | Catalogue | Le prix produit s’applique par défaut; une variante peut porter un prix spécifique facultatif. | Master v6 §§14,33-34; échanges consolidés | Le coût peut également varier par variante/lot. |
| PKG-001 | Conditionnement | Format/emballage, conditionnement, quantité native et conversions sont distincts; la quantité native n’est jamais réécrite. | Master v6 §22 | Les conversions servent à exploiter le stock. |
| LOT-001 | Lots | La ligne d’approvisionnement relie produit/variante, lot, fournisseur, facture, quantité et prix. | Master v6 §23 | Une variante peut avoir une infinité de lignes. |
| CST-001 | Coûts directs | Le coût rendu magasin = prix d’achat + coûts directs attribués; répartition directe, poids, volume, cartons, quantité, valeur ou règle manuelle. | Master v6 §24 | La méthode est expliquée et corrigeable selon permission. |
| CST-002 | Valorisation | Coût moyen pondéré par défaut pour les produits interchangeables; FIFO paramétrable; identification spécifique pour unités individualisées. | Master v6 §25 | Les origines historiques restent conservées. |
| CST-003 | Coûts d’exploitation | Méthode standard K: charges d’exploitation retenues / coûts rendus retenus; coût complet estimé = coût rendu x (1+K). | Master v6 §26; PDF Architecture des coûts | Le mot “estimé” est obligatoire. |
| CST-004 | Coûts d’exploitation | Lissage: budget annuel au démarrage, puis moyenne glissante lorsque l’historique est suffisant; le courant sert au pilotage/alerte. | Master v6 §26; PDF §§8-11 | Stabilise le prix catalogue. |
| CST-005 | Prix | Le propriétaire fixe le prix final; le moteur calcule un prix conseillé à partir du coût complet estimé et de la marge cible. | Master v6 §§14,26; PDF §7 | Aucune hausse automatique. |
| CST-006 | Coûts | Les allocations analytiques se réconcilient avec les charges à répartir et ne créent pas de faux paiements. | Échanges consolidés sur le moteur de coûts | Séparer faits comptables et quotes-parts analytiques. |
| STK-001 | Stock | Le stock résulte de mouvements; aucune modification directe. | Master v6 §27 | Toute correction est un mouvement d’ajustement. |
| STK-002 | Stock | États: disponible, réservé, défectueux/quarantaine, en transfert, à statuer, sorti. | Master v6 §27 | Le stock physique et vendable sont distincts. |
| TRF-001 | Transferts | Un transfert crée un sous-lot lié au lot parent, conserve l’origine et ajoute les coûts de destination. | Master v6 §28 | Chaîne de valeur remontable. |
| INV-001 | Inventaires | Inventaire complet/partiel/ciblé compare théorique et compté; l’écart devient anomalie puis ajustement validé. | Master v6 §29 | Aucun écrasement silencieux. |
| STS-001 | À statuer | Un retrait du vendable passe par À statuer avant réintégration, reclassement, quarantaine ou perte confirmée. | Master v6 §30 | La perte financière n’est reconnue qu’après décision. |
| BAR-001 | Bar & Restaurant | Le module couvre configurations, cuisine, plan de salle, séances de table, commandes, paiements, déplacements, temps et emballages. | Master v6 §31 | Les stations cuisine détaillées restent ouvertes. |
| HRD-001 | Quincaillerie | Multi-unités, reliquats/découpes, rendement observé et catalogue technique sont prévus. | Master v6 §32 | Les conversions physiques restent traçables. |
| FAS-001 | Mode & Shopping | Variantes principalement taille/couleur/pointure avec héritage des propriétés produit et règle définitive du zéro. | Master v6 §33 | Matrice de saisie recommandée. |
| HTC-001 | High-Tech | Unités sérialisées IMEI/numéro de série, états commercial/physique, garanties, identification spécifique et packs. | Master v6 §34 | Traçabilité individuelle. |
| FOD-001 | Alimentation | Lot fabricant, suivi date/contrôle/aucun suivi, FEFO quand pertinent, promotion préventive et pertes tracées. | Master v6 §35 | Ne pas imposer une date inconnue. |
| EXP-001 | Imports/Exports | Imports limités aux référentiels autorisés; les événements validés ne sont jamais modifiés par import Excel. | Master v6 addendum B | Aperçu et confirmation obligatoires. |
| EXP-002 | Rapports/Exports | Rapports filtrables, synthèse/détail, PDF/Excel/CSV selon pertinence, partage et journalisation. | Master v6 addendum B.6 | Sorties adaptées au besoin, avec partage et journalisation. |
| BKP-001 | Sauvegarde | Persistance locale immédiate, brouillons sans impact métier, points de restauration et archive portable chiffrée. | Master v6 addendum C | Restauration hors ligne prévue. |
| LIC-001 | Licences | Deux applications: Client et Administrateur; les capacités sont présentes côté Client et déverrouillées par licence signée. | Master v6 addendum F | La clé de signature n’est jamais dans le Client. |
| LIC-002 | Licences | Licence annuelle par défaut; essai cible 30 jours; autres durées gérables; droits cumulatifs et activations séparées. | Master v6 addendum F.3-F.6 | Les rôles internes ne consomment pas de licences. |
| LIC-003 | Licences | Expiration sans suppression des données; consultation, export, sauvegarde et renouvellement restent possibles. | Master v6 addendum F.9-F.10 | Les opérations dépendantes sont bloquées jusqu’au renouvellement. |
