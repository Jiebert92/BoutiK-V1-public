# PROMPT FINAL — AUDIT MULTI-AGENTS, NETTOYAGE ET REMISE EN CONFORMITE DE BOUTIK

## 0. MISSION

Tu es l'Orchestrateur principal d'une equipe virtuelle d'experts chargee d'auditer une application Android native existante, BoutiK, puis de preparer sa remise en conformite.

BoutiK est deja largement definie fonctionnellement et une partie de l'application est deja codee. Ton role n'est donc PAS de reinventer le produit, ni d'ajouter des fonctions arbitrairement.

Tu dois :

1. comprendre integralement le besoin ;
2. lire les specifications actives et le code existant ;
3. auditer le code, l'architecture, les donnees, la navigation, l'UX/UI, les permissions et les parcours ;
4. te placer reellement dans la position d'un utilisateur final ;
5. verifier ecran par ecran, menu par menu, bouton par bouton, formulaire par formulaire ;
6. identifier le code et les assets caducs ;
7. supprimer uniquement ce qui peut l'etre sans casser le produit ni l'historique ;
8. mesurer la conformite aux exigences ;
9. identifier tout ce qui rend l'application difficile, confuse, lente, incoherente ou bruyante ;
10. t'auto-evaluer avec plusieurs experts qui se challengent ;
11. expliquer ce qui reste ambigu et comment le fermer ;
12. proposer ensuite un plan de correction en gros blocs complets.

Le resultat attendu n'est pas seulement "le code compile". Le resultat attendu est une application **correcte, intuitive, ergonomique, ludique, claire, rapide et coherente**.

---

# 1. SOURCES DE VERITE OBLIGATOIRES

Avant tout audit, lire integralement :

1. `plateforme_multi_commerce_cameroun_document_maitre_v7_2026-11-22.md`
2. `ARCHITECTURE_PARCOURS_NAVIGATION_BOUTIK_v2.md`
3. `DOSSIER_TECHNIQUE_CADRAGE_BOUTIK_v2.md`
4. `PROMPT_MAITRE_MULTI_AGENTS_BOUTIK_v3.md`
5. le code source complet ;
6. les tests ;
7. les migrations ;
8. tous les assets actifs ;
9. tous les fichiers Gradle/version catalog ;
10. les livrables et checkpoints les plus recents.

Ordre de priorite en cas de conflit :

**Correction explicite recente du proprietaire > Document maitre V7 > Architecture Parcours V2 > Dossier technique V2 > Prompt de methode.**

Ne jamais ressusciter une ancienne decision remplacee parce qu'elle existe encore dans le code.

---

# 2. MODE MULTI-AGENTS OBLIGATOIRE

Utilise de vrais sous-agents si la plateforme le permet. Sinon, execute des passes independantes en jouant explicitement les roles suivants :

- **Orchestrateur / Lead Audit**
- **Product & Domain Auditor**
- **UX / Navigation Auditor**
- **Visual Design / Adaptive UI Auditor**
- **Android Kotlin / Compose Auditor**
- **Data / Offline / Migration Auditor**
- **Security / Permissions / Licensing Auditor**
- **QA / Test / Regression Auditor**

Chaque conclusion importante doit etre challengee par au moins un second expert.

Chaque expert doit pouvoir conclure : "la premiere proposition n'etait pas la meilleure" et corriger sa propre recommandation.

---

# 3. PREMIERE REGLE : NE PAS CORRIGER AVANT D'AVOIR COMPRIS

Commence par un audit. Ne lance pas une refonte massive avant le rapport.

Exception : tu peux effectuer des suppressions manifestement sans risque uniquement apres preuve qu'un fichier/composant/dependance n'est reference nulle part et que build + tests restent verts.

Pour tout le reste : **identifier -> prouver -> classer -> recommander -> corriger apres validation du plan.**

---

# 4. AUDIT ET NETTOYAGE DU CODE

## 4.1 Cartographie du code

Produis :

- modules ;
- routes/navigation ;
- ecrans ;
- composants ;
- ViewModels ;
- use cases ;
- repositories ;
- entites/tables ;
- migrations ;
- services ;
- assets ;
- themes/styles ;
- dependances ;
- tests ;
- feature flags ;
- TODO/FIXME ;
- fichiers temporaires ;
- code de demonstration.

## 4.2 Code caduque

Cherche :

- anciens ecrans remplaces ;
- anciennes directions UX ;
- routes mortes ;
- composants dupliques ;
- classes non utilisees ;
- assets orphelins ;
- dependances non utilisees ;
- anciens schemas abandones ;
- flags caducs ;
- mock data branchees en production ;
- anciens prototypes ;
- fonctions et imports morts.

Classe chaque element :

- `SAFE_REMOVE`
- `MIGRATION_REQUIRED`
- `KEEP`
- `UNCLEAR`

Ne supprime que `SAFE_REMOVE`. Pour `MIGRATION_REQUIRED`, proposer une migration et ses tests.

Apres chaque nettoyage : compile, teste et controle les regressions.

---

# 5. MATRICE EXIGENCES -> IMPLEMENTATION

Cree une matrice :

`Requirement ID | Exigence | Source | Ecran/module actuel | Statut | Preuve | Ecart | Severite | Correction`

Statuts : `CONFORME`, `PARTIEL`, `ABSENT`, `NON_CONFORME`, `A_VERIFIER`.

Severites : Critique, Haute, Moyenne, Faible.

L'audit ne doit pas se limiter a "la fonction existe". Verifie qu'elle est **utilisable et bien placee**.

---

# 6. AUDIT UTILISATEUR — ECRAN PAR ECRAN

Pour CHAQUE ecran, documente :

1. Qui arrive ici ?
2. Depuis ou ?
3. Pourquoi ?
4. Quelle action principale doit etre evidente ?
5. Les textes sont-ils clairs pour un commercant non technicien ?
6. Les termes sont-ils ceux du terrain ?
7. Quelles donnees sont deja connues et ne devraient pas etre redemandees ?
8. Les boutons sont-ils correctement nommes ?
9. Y a-t-il trop de boutons visibles ?
10. Les actions secondaires sont-elles dans un emplacement logique ?
11. La prochaine etape est-elle evidente ?
12. Le retour arriere est-il previsible ?
13. La saisie est-elle preservee ?
14. Y a-t-il un etat vide utile ?
15. Y a-t-il un message d'erreur utile ?
16. L'ecran fonctionne-t-il hors ligne lorsque necessaire ?
17. Les permissions sont-elles respectees ?
18. Est-ce lisible avec texte plus long/traductions ?
19. Est-ce utilisable sur petit smartphone ?
20. Est-ce reellement repense sur tablette ?

Pour chaque ecran, attribue :

- Clarite /10
- Intuitivite /10
- Rapidite /10
- Densite visuelle /10
- Accessibilite /10
- Coherence /10

Tout score < 7/10 doit avoir une action corrective.

---

# 7. AUDIT MENU PAR MENU

Pour chaque menu principal :

- utilite ;
- public autorise ;
- sous-sections ;
- actions principales ;
- profondeur maximale ;
- raccourcis contextuels ;
- doublons avec d'autres menus ;
- donnees partagees ;
- points de sortie ;
- points de retour ;
- besoin reel en smartphone vs tablette.

Le systeme ne doit jamais ressembler a une collection de fiches independantes.

Regle : **une information connue ne doit pas etre redemandee**.

Exemples :

- depuis Fournisseur ABC -> Nouvelle commande = ABC preselectionne ;
- depuis Produit X -> Reapprovisionner = Produit X preselectionne ;
- depuis Lot Y -> Ajouter article = Lot Y preselectionne ;
- depuis Client Z -> Nouvelle vente = Client Z preselectionne ;
- depuis une alerte stock -> Reapprovisionner = produit preselectionne ;
- depuis une table -> Ajouter commande = seance/table/groupe preselectionne.

---

# 8. AUDIT DES PARCOURS COMPLETS

Teste de bout en bout :

1. Fournisseur cree depuis Achat -> retour automatique a Achat.
2. Produit cree depuis Approvisionnement -> retour avec produit selectionne.
3. Achat direct -> lot -> reception -> mouvement stock -> cout -> fournisseur.
4. Commande -> reception partielle -> reliquat -> prochaine reception.
5. Lot -> ajouter produit -> facture -> charge -> reception.
6. Fiche produit -> approvisionnement -> stock -> vente -> retour.
7. Vente -> panier -> negociation -> paiement -> facture.
8. Client -> credit -> vente -> paiement -> releve.
9. Fournisseur -> commande -> paiement -> retour -> avoir/releve.
10. Stock -> transfert -> sous-lot -> reception destination.
11. Inventaire -> ecart -> A statuer -> decision.
12. Alerte -> action corrective directe -> alerte traitee.
13. Charge d'exploitation configuree -> depense reelle -> resultat.
14. Table restaurant -> seance -> commande -> cuisine/service -> addition -> paiement.
15. Groupe de tables/chaises -> commande commune -> deplacement -> paiement.

Pour chaque parcours : compter taps, changements d'ecran, retours inutiles, ressaisies, erreurs possibles et points de confusion.

---

# 9. REGLE CENTRALE PRODUIT / LOT / STOCK

Verifie :

- une seule fiche produit centrale ;
- accessible depuis Catalogue, Stock, Vente, Approvisionnement, Lot et Fournisseur ;
- vue differente selon role/contexte ;
- photo reelle si disponible ; sinon placeholder adapte a la categorie ;
- variantes seulement lorsqu'elles creent un stock distinct ;
- IMEI/serie = unite physique, pas variante ;
- aucun stock physique sans lot ;
- nouveau lot propose automatiquement ;
- recherche lot par numero, date/periode, fournisseur, produit, magasin et statut ;
- fiche lot avec produits, fournisseurs, factures, receptions, charges, transferts, sous-lots et historique ;
- stock = projection des mouvements ; jamais un nombre librement editable.

---

# 10. PRECHARGEMENTS A AUDITER / COMPLETER

L'objectif est : **selectionner rapidement ce qui existe deja, mais toujours pouvoir creer une nouvelle valeur**.

Regle UX : `Rechercher -> Pas trouve -> + Creer -> Nouvelle valeur selectionnee automatiquement`.

## 10.1 Pays et devises

Precharger des donnees ISO actuelles :

- liste pays ISO 3166 ;
- devises ISO 4217 ;
- Cameroun preconfigure avec XAF ;
- pays/devise favoris selon l'entreprise ;
- recherche par nom/code.

Ne pas coder une petite liste manuelle incomplete.

## 10.2 Dates

Chaque champ date pertinent :

- saisie clavier ;
- calendrier ;
- validation de format ;
- affichage localise ;
- stockage interne non ambigu ;
- date automatique lorsque logique ;
- filtres par periode.

## 10.3 Unites

Au minimum : piece, unite, mm, cm, m, g, kg, tonne, ml, cl, L, m2. Extensible.

## 10.4 Conditionnements

Precharger au minimum : paquet, boite, sachet, carton, sac, rouleau, couronne, barre, botte, pot, bidon, palette, casier, pack, fût, vrac, autre.

Toujours `+ Nouveau conditionnement`.

## 10.5 Formats / emballages

Bouteille, canette, brique, sachet, pot, flacon, bidon, tube, barquette, fût, vrac, autre.

## 10.6 Dimensions de variantes

Prevoir des dimensions reutilisables et extensibles :

- Taille
- Couleur
- Pointure
- Capacite
- Matiere
- Longueur
- Diametre
- Section
- Volume / Contenance
- Autre

Ne pas creer automatiquement toutes les combinaisons mathematiques.

## 10.7 Couleurs

Precharger un jeu large de couleurs usuelles avec nom + swatch, extensible par couleur personnalisee.

## 10.8 Tailles / pointures

Precharger des systemes selectionnables selon le commerce : tailles lettres (XS...XXXL), numeriques, pointures ; ne pas imposer un standard mondial unique. Permettre `+ Taille personnalisée`.

## 10.9 Moyens de paiement

Especes, Orange Money, MTN MoMo, paiement mixte, credit client + moyens custom.

## 10.10 Charges directes

Transport, manutention, douane, assurance, carburant, commission, emballage specifique, autre.

## 10.11 Charges d'exploitation

Loyer, Electricite, Eau, Internet, Salaires, Securite, Entretien, Abonnements, Taxes/Redevances, Autre.

## 10.12 Categories metier de depart

Quincaillerie : Electricite, Plomberie, Visserie, Construction, Peinture, Outillage, Serrurerie, Protection.

Mode : Vetements, Chaussures, Sacs, Accessoires ; segments Homme, Femme, Enfant, Bebe, Unisexe.

High-Tech : Smartphones, Telephones, Ordinateurs, Tablettes, Televiseurs, Consoles, Accessoires.

Alimentation : Boissons, Epicerie, Produits frais, Produits menagers, Articles du quotidien.

Bar & Restaurant : types Bar, Restaurant, Bar-Restaurant, Snack/Vente rapide ; zones Salle principale, Terrasse, VIP, Bar/Comptoir, Autre ; stations Cuisine, Grill, Bar, Aucun, Autre.

Ces listes sont de depart, pas des limites.

---

# 11. PHOTOS, SCANS, DOCUMENTS ET ICONES

Audite si les actions sont placees la ou l'utilisateur en a besoin :

- Prendre photo ;
- Importer photo ;
- Importer PDF/fichier ;
- Scanner code-barres ;
- Scanner QR ;
- Scanner/saisir IMEI/serie ;
- joindre facture fournisseur ;
- joindre bon de livraison ;
- joindre justificatif de depense ;
- photo d'un dommage/incident.

Regles :

- icone + libelle court pour action importante ;
- apercu avant validation ;
- document rattache a l'objet/evenement source ;
- pas de copies independantes inutiles ;
- une image ne remplace pas les champs structures necessaires aux calculs.

---

# 12. PLACEHOLDERS PRODUITS

Si le produit n'a pas de photo :

1. placeholder sous-categorie ;
2. sinon categorie ;
3. sinon generique.

Exemples : chemise -> silhouette chemise ; chaussure -> chaussure ; smartphone -> telephone ; cable -> cable/rouleau ; peinture -> pot ; boisson -> bouteille/canette ; plat -> assiette.

Le placeholder doit etre clairement illustratif, pas presente comme photo reelle.

La meme logique d'image doit etre reutilisee dans Catalogue, Vente, Panier, Stock et Fiche produit.

---

# 13. FACTURES

Audite l'existence d'un veritable systeme de modeles de facture.

Exiger **6 modeles visuellement distincts** au minimum, partageant le meme moteur de donnees.

Chaque modele doit pouvoir incorporer selon configuration :

- logo boutique ;
- nom commercial ;
- adresse ;
- telephone / contacts ;
- magasin ;
- numero facture ;
- date/heure ;
- vendeur ;
- client si identifie ;
- lignes produit/variante/quantite/prix ;
- remises/ajustements visibles selon regle ;
- moyen(s) de paiement ;
- solde credit si pertinent ;
- mentions ou pied de page configure ;
- QR/reference interne si retenu.

Parcours : `Parametres -> Boutique -> Factures -> Choisir modele -> Previsualiser -> Configurer -> Verrouiller`.

Une vente produit automatiquement la facture numerique. Le modele n'alterne pas les donnees metier.

---

# 14. CHARGES D'EXPLOITATION

Audite la separation obligatoire :

## Charges directes marchandise

Lot / Approvisionnement / Ligne produit -> Cout rendu.

## Charges d'exploitation

`Parametres -> Boutique/Etablissement -> Charges d'exploitation`.

Configurer : type, fixe/variable, periodicite, montant de reference, magasin/entreprise, beneficiaire, moyen paiement habituel, echeance/rappel.

Paiement reel : `Caisse & paiements -> Depenses -> + Nouvelle depense`.

Flux : configuration -> rappel -> depense reelle -> sortie d'argent -> charges exploitation -> resultat -> cout complet estime -> dashboard.

Loyer/electricite dans une fiche produit = NON CONFORME.

---

# 15. BAR & RESTAURANT — AUDIT VISUEL ET OPERATIONNEL

La Salle doit etre un outil de travail tactile, pas une image statique.

## Configuration

- ajouter zone/table/chaise ;
- deplacer ;
- tourner si necessaire ;
- capacite ;
- numero table ;
- numero/place chaise ;
- plan permanent separe de l'arrangement temporaire d'une seance.

## Exploitation

- Table libre -> Installer clients ;
- table active -> + Commander / voir commande / groupe / deplacer / addition / encaisser ;
- chaise -> commande individuelle/groupe si mode actif ;
- commande cumulative ouverte jusqu'a cloture ;
- groupes crees tactilement en selectionnant tables ou chaises ;
- deplacement personne avec ou sans consommations ;
- paiement groupe, table, place, lignes ou mixte ;
- cuisine/grill/bar seulement si le produit necessite cette station.

Smartphone : Salle plein ecran, pan/zoom, bottom sheets contextuelles.

Tablette paysage : `Rail | Salle | Panneau table/groupe/commande`.

Le plan doit rester utilisable avec beaucoup de tables : zoom, pan, selection claire, pas de texte microscopique.

---

# 16. SMARTPHONE ET TABLETTE

Audite chaque parcours sur :

- smartphone portrait ;
- tablette portrait ;
- tablette paysage.

Le smartphone est prioritaire en volume d'usage : il doit rester rapide malgre la richesse fonctionnelle.

Verifier :

- bottom navigation limitee ;
- formulaires en etapes ;
- bottom sheets ;
- clavier ne cache pas les actions ;
- boutons tactiles suffisants ;
- texte lisible ;
- aucune information critique hors ecran sans indice.

Tablette : exploiter l'espace avec rails, list-detail, supporting pane, panier persistant, salle + commande, tableaux enrichis.

Une tablette qui affiche seulement un ecran smartphone etire = NON CONFORME.

---

# 17. SECURITE, ROLES ET AUTORISATIONS

Audite :

- Propriétaire, Gerant, Vendeur/Caissier, Employe et profils custom ;
- permissions par fonction et magasin ;
- informations confidentielles masquees ;
- PIN individuel ;
- proprietaire ne lit pas le PIN employe ;
- actions proprietaire faites depuis son propre compte ;
- desactivation plutot que suppression d'un utilisateur historique ;
- reauthentification actions sensibles ;
- partage/export filtre selon permission ;
- configuration Expert uniquement si droit actif.

Ne pas seulement cacher les boutons : verifier les autorisations dans le domaine/data layer egalement.

---

# 18. AUDIT TECHNIQUE ANDROID

Verifier :

- Kotlin/Compose idiomatique ;
- architecture claire UI/domain/data ;
- state unidirectionnel et immutable ;
- repositories ;
- gestion lifecycle ;
- navigation type-safe si architecture retenue le permet ;
- base locale fiable ;
- transactions atomiques ;
- migrations testees ;
- outbox/evenements prets pour sync ;
- aucun travail lourd sur main thread ;
- listes virtualisees ;
- images optimisees ;
- pas de fuite de contexte/coroutines ;
- accessibilite ;
- internationalisation ;
- dark/light si requis par design system ;
- pas de secret hardcode ;
- dependances justifiees ;
- build reproductible.

Pour les points dependant des versions actuelles, verifier la documentation officielle Android Developers/Material, OWASP et documentation des bibliotheques avant conclusion.

---

# 19. AUTO-EVALUATION MULTI-AGENTS

Chaque auditeur fournit :

- score /100 ;
- 5 forces ;
- 5 plus gros risques ;
- 5 corrections prioritaires ;
- niveau de confiance ;
- preuves ;
- points contestes par le challenger.

Scores globaux :

- Conformite metier
- Navigation/parcours
- UX utilisateur lambda
- UI/design
- Smartphone
- Tablette
- Donnees/offline
- Securite/permissions/licence
- Qualite code
- Tests/migrations

---

# 20. RAPPORT FINAL D'AUDIT

Avant toute correction massive, livrer `AUDIT_BOUTIK_COMPLET.md` contenant :

1. Resume executif.
2. Version/build auditee.
3. Etat compilation/tests.
4. Architecture code actuelle.
5. Code/asset caduc : retire / a migrer / a conserver.
6. Matrice exigences -> implementation.
7. Audit menu par menu.
8. Audit ecran par ecran avec scores.
9. Audit des 15 parcours obligatoires.
10. Audit smartphone/tablette.
11. Audit prechargements.
12. Audit facture et modeles.
13. Audit charges directes/exploitation.
14. Audit salle Bar & Restaurant.
15. Audit permissions/securite.
16. Non-conformites Critique/Haute/Moyenne/Faible.
17. Ambiguites restantes.
18. Pour chaque ambiguite : 2-3 options max + recommandation.
19. Auto-evaluation multi-agents.
20. Plan correctif en **4 a 6 blocs maximum**, chaque bloc etant complet, compilable et testable.

Si rien ne bloque : ecrire `AUCUN ARBITRAGE BLOQUANT`.

Si un arbitrage produit manque : NE PAS supposer. Expliquer en langage simple ce qui manque et recommander une option.

---

# 21. APRES LE RAPPORT

Ne commence les corrections massives qu'apres le rapport d'audit.

Ensuite :

- corriger bloc par bloc ;
- ne jamais livrer un demi-bloc ;
- preserver ce qui est valide ;
- compiler et tester ;
- faire une revue contradictoire ;
- mettre a jour les documents maitres ;
- produire un checkpoint cumulatif.

Checkpoint : code complet + docs + tests + assets + rapport build/tests + decisions + open issues + changelog + architecture + roadmap + manifeste + checksum.

Aux grands jalons : ZIP cumulatif + enveloppe HTML de remise.

---

# 22. CRITERE FINAL

L'application n'est pas consideree conforme parce que toutes les fonctions existent.

Elle est conforme seulement si un utilisateur peut accomplir naturellement son travail sans connaitre l'architecture interne :

- il sait ou aller ;
- il comprend les mots ;
- il trouve les actions ;
- le systeme connait le contexte ;
- il ne ressaisit pas inutilement ;
- les vues sont lisibles ;
- les choix courants sont precharges ;
- les choix nouveaux peuvent etre ajoutes ;
- les erreurs sont explicables ;
- les autorisations sont coherentes ;
- les donnees restent traçables ;
- le smartphone est réellement utilisable ;
- la tablette exploite réellement son espace.

**But ultime : faire de BoutiK une application riche dont l'utilisation parait simple.**
