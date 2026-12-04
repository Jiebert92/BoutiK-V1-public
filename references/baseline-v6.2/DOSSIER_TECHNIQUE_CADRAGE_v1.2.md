# Dossier technique de cadrage - v1.2

**Projet :** Plateforme de gestion multi-commerce pour le Cameroun  
**Date :** 20 novembre 2026  
**Statut :** cadrage technique actif, prêt pour spécification  
**Source fonctionnelle :** `PROJECT_MASTER_v6.2_ACTIF.md`  
**Registre normatif :** `DECISIONS_ACTIVES_v6.2.md`

## Règle anti-divergence

Ce dossier ne recopie plus le document maître. Les règles métier, le périmètre et les statuts vivent dans le document maître et le registre. Le présent fichier contient uniquement le cadrage technique. En cas de conflit, le registre puis le document maître prévalent.

## Gate d'exécution actuel

- Audit, architecture de l'information, navigation, modèle de domaine et spécifications : **autorisés**.
- Prototypes techniques isolés et jetables : **autorisés** s'ils sont identifiés comme tels.
- Code de production : **après validation de l'audit**.
- Design system de production et développement visuel massif : **interdits tant que la direction UX n'est pas choisie**.

## CADRAGE TECHNIQUE POUR PASSAGE DE LA VISION AU PRODUIT

### Objectif du dossier technique
  
Le prochain livrable de conception doit permettre à une équipe différente de reprendre le projet et de produire maquettes, code, tests, données et livrables sans réinterpréter les règles métier déjà verrouillées.  
Le dossier technique complet doit couvrir neuf blocs, dans cet ordre :
- Architecture de l'information et carte de navigation ;
- Catalogue exhaustif des écrans et états ;
- Système adaptatif smartphone/tablette ;
- Design system et composants ;
- Parcours fonctionnels et machines d'état ;
- Modèle de domaine et modèle de données ;
- Architecture logicielle Android offline-first ;
- Sécurité, persistance, sauvegarde, licence et points d'intégration sync ;
- Stratégie de tests, migrations, déploiement et critères d'acceptation.

### Politique multi-écran

#### Smartphone
- Expérience pensée nativement pour largeur compacte ;
- Portrait prioritaire ;
- paysage smartphone non prioritaire pour la V1, mais l'application ne doit pas casser ;
- tâches focalisées, une surface principale à la fois ;
- navigation basse/contextuelle et actions principales accessibles au pouce ;
- formulaires progressifs plutôt que pages longues ;
- aucune simple réduction d'une interface tablette.

#### Tablette portrait
- Expérience dédiée aux largeurs moyennes ;
- rail/navigation persistante lorsque l'espace le permet ;
- davantage de résumé contextuel visible ;
- list/detail possible suivant la hauteur et la tâche ;
- conservation de l'état à la rotation.

#### Tablette paysage
- Expérience dédiée aux largeurs étendues ;
- navigation latérale ;
- exploitation de 2 ou 3 zones selon le parcours ;
- liste et détail simultanés ;
- supporting pane pour panier, alertes, résumé, inspecteur, filtres ou actions ;
- tableaux et matrices plus denses lorsque cela améliore réellement la productivité ;
- aucune simple mise à l'échelle d'un écran smartphone.

#### Politique technique recommandée
  
Ne pas coder isTablet. Utiliser les classes de taille de fenêtre Android afin que l'interface réagisse à l'espace réellement disponible, y compris rotation, fenêtre partagée et futur grand écran.  
Politique de départ :
- Compact \< 600dp : smartphone compact ;
- Medium 600 à \<840dp : tablette portrait / grande fenêtre intermédiaire ;
- Expanded 840 à \<1200dp : tablette paysage ;
- Large et Extra-large : raffinements futurs.  
La hauteur doit également empêcher les deux-panes lorsque la fenêtre est trop basse.

### Navigation primaire conceptuelle
  
La navigation finale doit être pilotée par le rôle, le métier activé, la configuration ciselée et les permissions. Il n'existe donc pas un menu identique pour tous.  
Noyau de destinations candidat :
- Accueil/Tableau de bord ou tâche principale ;
- Vente/Caisse ou activité principale du rôle ;
- Catalogue/Produits ;
- Stock ;
- Achats/Approvisionnements ;
- Clients ;
- Fournisseurs ;
- Rapports ;
- Alertes/À traiter ;
- Administration/Paramètres selon permissions.  
Le serveur, vendeur, gérant et propriétaire n'atterrissent pas au même endroit.

### Patrons adaptatifs recommandés

#### List-detail
  
À utiliser pour :
- catalogue et fiche produit ;
- clients et compte client ;
- fournisseurs et compte fournisseur ;
- employés et fiche employé ;
- approvisionnements ;
- lots ;
- alertes ;
- rapports.  
Smartphone : liste puis détail plein écran.  
Tablette paysage : liste à gauche, détail à droite.

#### Supporting pane
  
À utiliser pour :
- vente avec panier ;
- clôture de caisse ;
- détail d'une alerte avec journal associé ;
- fiche produit avec disponibilité/résumé ;
- réception avec résumé lot/frais ;
- Bar & Restaurant avec commande active ou détail table.

#### Feed/dashboard
  
À utiliser pour : tableau de bord propriétaire, opportunités, alertes, synthèses magasin.

### Architecture fonctionnelle de l'UI
  
Chaque écran doit être documenté avec :
- Screen ID ;
- rôle(s) autorisé(s) ;
- métier(s) concerné(s) ;
- préconditions ;
- objectif utilisateur ;
- données affichées ;
- actions primaires/secondaires ;
- validations ;
- erreurs ;
- état vide ;
- chargement/persistance ;
- brouillon ;
- confirmation ;
- événements journalisés ;
- alertes générées ;
- comportement Compact/Medium/Expanded ;
- portrait/paysage ;
- accessibilité ;
- critères d'acceptation.

### Système de composants à spécifier
- AppShell adaptatif ;
- BottomNav/NavRail/NavDrawer adaptatifs ;
- TopAppBar contextuelle ;
- cartes KPI ;
- tuiles d'alerte ;
- ProductCard/VariantMatrix ;
- SearchBar globale ;
- FilterSheet/FilterPane ;
- MoneyField ;
- QuantityField ;
- UnitConditioningPicker ;
- CustomerPicker ;
- SupplierPicker ;
- LotPicker ;
- DateRangePicker ;
- DocumentAttachment ;
- PhotoAttachment ;
- AuditTimeline ;
- StatusChip ;
- SyncStatus ;
- Save/Persistence status discret ;
- Numeric keypad/POS keypad ;
- destructive/sensitive action confirmation ;
- empty/error/offline states ;
- tables/matrices adaptatives ;
- dialogs/bottom sheets/context menus.

### Direction technique Android proposée pour le dossier
- Kotlin natif ;
- Jetpack Compose ;
- Material 3 / Material 3 Adaptive ;
- Navigation adaptée à WindowSizeClass ;
- architecture en couches UI / domaine / data ;
- ViewModel + état UI immutable ;
- repositories comme frontière de la donnée ;
- base locale comme source opérationnelle pour l'offline-first ;
- journal d'événements/outbox conçu dès le modèle de données ;
- synchronisation derrière une interface séparée afin de pouvoir prototyper plusieurs moteurs ;
- tâches différées via mécanisme Android adapté ;
- formats d'import/export et sauvegarde versionnés ;
- enveloppes de permissions/licences séparées des règles métier.

### Domaines de données qui devront devenir des agrégats/entités explicites
- Enterprise ; Store/Establishment/Warehouse ; User ; Role ; PermissionProfile ;
- Client ; Supplier ;
- Category ; Subcategory ; Segment ; Brand ; ProductModel ; Variant ; PhysicalUnit ;
- PackagingFormat ; Conditioning ; Conversion ;
- ProcurementLot ; ProcurementLine ; ManufacturerBatch ; SubLot/Transfer ;
- PurchaseOrder ; Shipment ; Receipt ; SupplierInvoice ; SupplierPayment ;
- StockMovement ; InventoryCount ; Reservation ; ToDecideCase ;
- Sale ; SaleLine ; PriceAdjustment ; LineGroup ; Payment ; CashSession ;
- CustomerAccountMovement ; SupplierAccountMovement ;
- Expense ; OperatingCost ; AllocationRule ;
- Alert ; AuditEvent ; Attachment ;
- LicenseEntitlement ; Activation ; ConfigurationProfile ;
- SyncEvent ; SyncEnvelope ; BackupPoint.  
Les noms finaux seront normalisés dans le modèle technique. Les soldes et stocks restent des projections calculées à partir des mouvements, conformément aux décisions métier.

### Machines d'état à formaliser
  
Le dossier doit fournir au minimum :
- commande fournisseur ;
- réception ;
- transfert ;
- réservation client ;
- cash session/caisse ;
- alerte ;
- À statuer ;
- séance Bar & Restaurant ;
- commande restaurant ;
- licence/activation ;
- synchronisation ;
- sauvegarde/restauration.

### Contrats de données et immuabilité
  
Séparer :
- données de référence modifiables avec historique ;
- événements métier immuables ;
- projections calculées ;
- brouillons ;
- pièces jointes ;
- données de configuration ;
- secrets et données de sécurité.  
Les modifications d'un objet historique utilisent identifiant stable, version, date d'effet et audit. Les ventes/paiements/mouvements validés ne sont jamais réécrits par import Excel.

### Internationalisation à prévoir dès le code
- aucune chaîne utilisateur en dur ;
- ressources localisées ;
- formats date, heure, nombre, monnaie et pluriels localisés ;
- architecture RTL-compatible même si les langues finales ne sont pas toutes choisies ;
- français et anglais prioritaires pour la V1 camerounaise ;
- choix final des huit langues à verrouiller séparément, sans supposer automatiquement italien/allemand ;
- langue initiale = langue de l'appareil si supportée, sinon fallback ;
- changement de langue possible depuis l'onboarding et les paramètres.

### Matrice des livrables de conception avant code
- Product Requirements Master dérivé du MD maître ;
- Sitemap / Information Architecture ;
- Role x Permission x Destination Matrix ;
- Feature x Business Vertical Matrix ;
- Screen Inventory ;
- User Flow Pack ;
- State Machine Pack ;
- Responsive/Adaptive Layout Specification ;
- Design System Specification ;
- Wireframes smartphone ;
- Wireframes tablette portrait ;
- Wireframes tablette paysage ;
- High-fidelity UI ;
- Domain Model ;
- ERD / database schema ;
- Event/Audit schema ;
- Import/Export schemas ;
- Backup/License/Sync envelope schemas ;
- Architecture Decision Records ;
- Test/Acceptance Matrix ;
- Implementation backlog / vertical slices ;
- Guide de reprise pour développeur.

### Ordre recommandé de production
  
Phase 0 : figer la baseline fonctionnelle à partir du document maître.  
Phase 1 : architecture de l'information et matrice rôles/métiers.  
Phase 2 : inventaire exhaustif des écrans, états et parcours.  
Phase 3 : règles adaptatives et design system.  
Phase 4 : wireframes smartphone + tablette portrait + tablette paysage.  
Phase 5 : modèle de domaine, états, événements, schéma de données et contrats.  
Phase 6 : architecture Kotlin/Compose offline-first et ADRs.  
Phase 7 : prototype technique des risques : synchronisation locale, fichiers de sync, chiffrement/sauvegarde, licence offline, import Excel volumineux.  
Phase 8 : high-fidelity UI et prototype interactif.  
Phase 9 : construction par tranches verticales testables.

### Tranches verticales recommandées pour le code
- Shell application + onboarding + langue + identité + licence ;
- entreprise/magasin/utilisateur/permissions ;
- catalogue transversal ;
- lots/achats/réceptions/fournisseurs ;
- stock/mouvements/inventaire/transfert ;
- clients/vente/paiement/facturation/caisse ;
- dashboard/alertes/rapports ;
- verticales métier ;
- sauvegarde/restauration ;
- synchronisation après validation du prototype ;
- hardening, migrations et déploiement.

### Definition of Done du dossier technique
  
Le dossier n'est considéré complet que si une équipe externe peut répondre sans nouveau choix produit aux questions suivantes :
- quel écran s'ouvre pour chaque rôle ?
- comment atteindre chaque fonction ?
- quels champs sont obligatoires/facultatifs ?
- quelles règles déclenchent quelle action ?
- quelles données sont modifiables ou immuables ?
- comment l'UI change selon la taille disponible ?
- quelles données persistent hors ligne ?
- quels événements composent les soldes, stocks, coûts et audits ?
- quelles erreurs/conflits sont possibles et comment sont-ils traités ?
- quelles permissions protègent chaque action ?
- comment tester chaque fonctionnalité ?
- comment migrer une version du schéma à la suivante ?