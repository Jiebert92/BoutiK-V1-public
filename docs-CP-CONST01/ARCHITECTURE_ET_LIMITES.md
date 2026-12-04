# CP-CONST01 · Architecture et limites vérifiables

## Architecture cible, pas choix final de toutes les bibliothèques
Deux applications Android natives Kotlin/Jetpack Compose : Client et Administrateur. Domaine séparé de l’interface, de la persistance et des transports. Aucun remplacement du produit final par une WebView. Le HTML Opaline reste une référence visuelle/prototype.

Modules proposés : core-domain, core-access, core-audit, core-data-local, core-resilience, design-opaline, feature-sale, feature-cash, feature-stock, feature-supply, feature-accounts, feature-reports, feature-alerts, feature-settings, cinq adaptations métier ; admin-commercial et admin-license dans l’application Administrateur distincte. Ne pas créer cinq copies des moteurs communs.

Les recommandations Android offline-first et Room ont été consultées comme documentation technique, pas comme arbitrage définitif :
- https://developer.android.com/topic/architecture/data-layer/offline-first
- https://developer.android.com/training/data-storage/room/
- https://kotlinlang.org/docs/command-line.html
Le candidat Room/SQLite doit encore être comparé aux autres candidats de la baseline. Ce banc SQLite ne tranche ni la réplication ni le protocole .csync.

## Tranche effectivement construite
risk-prototype/kernel.py + schema.sql : banc Python/SQLite local isolé, sans interface graphique, sans réseau et sans dépendance tierce. Base vide à la création. Les données des tests sont exclusivement des fixtures synthétiques temporaires, pas des données commerciales réelles.
- Référentiels produit/client minimaux.
- Lots et lignes d’approvisionnement multi-fournisseurs.
- Commande sans stock ; réception partielle et ventilation accepté/refusé/à statuer.
- Quantité native conservée ; quantités d’exploitation en milli-unités pour ce prototype.
- Stock calculé par somme de mouvements.
- Vente transactionnelle, paiements mixtes enregistrés, facture interne instantanée, client anonyme ou identifié.
- Crédit sous plafond, solde client dérivé, encaissement ultérieur idempotent.
- Mise à statuer sans perte confirmée.
- Brouillons persistés, sans impact métier.
- Journal d’audit append-only protégé contre UPDATE/DELETE ordinaires.
- Identifiant d’opération + empreinte du contenu pour rejouer sans doublon ; conflit explicite si contenu changé.
- BEGIN IMMEDIATE, clés étrangères différées, WAL et synchronous FULL sur base fichier.

## Ce que les preuves ne disent PAS
Les tests passent sur Python/SQLite sous Linux. Ils ne prouvent ni le code Kotlin ni Android ni une application installable. Le test concurrent utilise deux connexions à LA MÊME base fichier, pas deux appareils hors ligne avec bases indépendantes. Le failpoint lève une exception après les mouvements ; il ne simule pas une coupure électrique matérielle. La réouverture teste la persistance, pas une restauration chiffrée.
Les objets Actor des tests sont injectés : ce n’est pas une authentification, un PIN sécurisé ou une licence signée. Le fichier SQLite n’est pas chiffré. Les triggers ne protègent pas contre un administrateur qui modifie le schéma. Les lectures techniques directes du banc ne constituent pas une API sécurisée. Ne pas y charger de données réelles.
Les paiements sont des faits enregistrés ; aucun débit bancaire/Mobile Money réel n’est exécuté.

## Sources natives livrées
native-domain/src/CommerceDomain.kt : types, validation de vente, calcul entier/décimal, contrat de repository atomique, validation de réception.
native-domain/src/NavigationPolicy.kt : destinations et contrôles de navigation par permission, magasin et licence ; droit Expert distinct.
Ces sources sont des brouillons isolés NON COMPILÉS. Pas de projet Gradle/Compose, pas d’adaptateur Android, pas d’APK. Le compilateur n’est pas installé et sa récupération a été refusée HTTP 403. Les tests du banc Python ne sont pas présentés comme une validation de ces sources.

## Hypothèses limitées du banc, non décisions produit
- XAF entier ; milli-unités ; limite numérique 10^12 ; arrondi HALF_UP par ligne d’approvisionnement. À remplacer par une politique versionnée et revue pour tous les conditionnements.
- Prix transactionnel fourni par l’appelant ; délégation de négociation non implémentée.
- Date portée sur la ligne d’approvisionnement uniquement pour tester le blocage de vente expirée ; le vrai modèle doit séparer batch fabricant et lot d’approvisionnement.
- Références UUID techniques, pas encore les références lisibles établissement/année/séquence.
- Vente à total nul bloquée dans ce banc ; offerts, retours et remises complètes restent à modéliser, sans changer les requis.
- Sur-réception bloquée dans le banc ; traitement métier d’un surplus à intégrer sans le transformer en règle produit nouvelle.
- Crédit simple par plafond ; dépassement exceptionnel, avances et avoirs non intégrés.
- Facture snapshot JSON interne ; modèle verrouillé d’établissement, rendu et partage non intégrés.
- Pas de contrôle d’ouverture de caisse ni de valorisation CMP ; pas de marge prétendument calculée.
- Les permissions de création sont vérifiées ; politique complète de lecture, multi-entreprise, sessions et réauthentification à implémenter.

## Suite de construction sans rouvrir le métier
1. Achever la couverture sémantique de la baseline initiale et la revue de l’audit. La validation graphique ne vaut pas approbation automatique de cet audit.
2. Monter la tranche native avec versions vérifiées, compilation reproductible, tests JVM et adaptateur local transactionnel.
3. Brancher vente/caisse/facture et réception/stock dans les composants Opaline figés ; tester les parcours croisés et les interruptions.
4. Étendre comptes complets, retours/réservations, coûts, transferts/inventaires, cinq métiers et application Administrateur.
5. Prototyper synchronisation, chiffrement, sauvegarde/restauration, licences signées et reprise avant verrouillage technique.
