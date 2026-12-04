# Livraison source · Bloc 5 : stock et transferts

Version : **0.0.22-BLOC05**. Base commerciale chiffrée : **version 6**.
Statut : **parcours et moteur livrés en sources ; compilation et recette Android non validées**.

## Ce que contient ce bloc

### 1. États et origine du stock
- Consultation par article et approvisionnement : disponible, réservé, quarantaine, en transit et à statuer.
- Recherche par article, lot ou zone ; zones et emplacements modifiables avec motif et audit.
- Conservation du lot, du fournisseur, de la facture fournisseur, de l’unité et de la date d’expiration.
- Initialisation officielle, multi-articles, en une transaction, une seule fois par magasin avant le premier mouvement. Une quantité nulle n’est pas chargée. Les coûts absents restent inconnus.
- Les dates dépassées ne rendent jamais un produit vendable. Le chargement initial expiré est directement isolé. L’isolement ultérieur des expirés est une commande explicite, tracée, proposée dans l’écran Stock. Il n’existe pas encore de tâche Android planifiée en arrière-plan.
- Suggestion FEFO : les dates les plus proches sont proposées en premier ; les lots expirés sont exclus. Cette recommandation physique ne valide aucune vente et ne remplace pas la méthode financière CMP/FIFO/spécifique du Bloc 4.

### 2. À statuer, quarantaine et pertes
- Ouverture d’un dossier pour casse, qualité, vol constaté, manquant à vérifier, expiration, incident de transfert ou autre constat.
- L’isolement retire la quantité du disponible sans confirmer automatiquement une perte.
- Décision autorisée, totale ou partielle : réintégration si non expiré, quarantaine, perte confirmée, retour fournisseur constaté.
- Les dossiers et décisions sont immuables. Chaque décision garde auteur, date, motif, opération et valorisation connue ou inconnue.
- Un garde-fou SQL interdit à l’ancien parcours de résolution de réception de consommer une quantité rattachée à un dossier de risque ouvert.
- L’écran distingue la valeur connue à risque des pertes confirmées connues et indique les dossiers dont le coût reste inconnu. Les valeurs à risque sont actuelles ; les pertes confirmées conservent leur instantané de décision. Aucun coût inconnu n’est assimilé à zéro.
- Le retour fournisseur sort le stock après constat ; il ne crée ni avoir fournisseur ni remboursement fictif. La gestion financière des avoirs n’est pas revendiquée ici.

### 3. Transferts multi-articles
Parcours : **demande avec réservation → acceptation destination → expédition → réception contrôlée, éventuellement partielle → transit soldé**.

- Les deux magasins appartiennent à la même société et doivent être accessibles à l’utilisateur avec les droits requis. Les droits intermagasins passent par une autorisation dédiée ; le garde de session normal n’est pas élargi.
- Le demandeur choisit explicitement le lot source et l’article correspondant du catalogue destination. L’unité de base doit être identique. Aucune conversion ou équivalence d’article n’est supposée.
- Les quantités sont réservées dès la demande. Refus ou annulation avant expédition libèrent la réservation. Si la date est devenue dépassée, la quantité libérée est isolée plutôt que remise en vente.
- L’expédition déplace le réservé vers le transit et crée les sous-lots destination traçables. L’origine fournisseur et facture est conservée.
- Les frais du déplacement sont répartis exactement selon les poids positifs déclarés et justifiés dans l’assistant. Le coût unitaire d’origine connu et les frais sont figés à l’expédition. Le coût destination reste inconnu si l’origine est inconnue. Le prix de vente destination n’est jamais écrasé.
- Le coût unitaire exact est conservé sous forme rationnelle. Lorsque la valeur d’achat transférée est fractionnaire, son champ monétaire d’affichage est arrondi et explicitement signalé dans les entrées de calcul ; l’unitaire exact n’est pas remplacé par cet arrondi.
- La réception distingue accepté, à statuer et quarantaine. Seul l’accepté devient disponible. Le manque reste en transit ; une quantité refusée ou douteuse doit être contrôlée, pas effacée.
- Un incident en transit ouvre un dossier à statuer à l’origine. Il ne confirme pas une perte automatiquement.
- Le solde en transit tient compte des réceptions et des incidents. Les révisions empêchent une validation sur un dossier modifié ; les quantités cumulées ne peuvent dépasser l’expédié.
- Un déclencheur SQL bloque la réception d’un sous-lot de transfert par l’ancien parcours d’achat, évitant une entrée sans sortie correspondante du transit.
- Le statut final signifie « transit soldé », pas « tous les contrôles de risque résolus » ; l’interface le précise.

**Limite de portée :** ce cycle utilise les magasins présents dans la même base locale chiffrée. Il ne simule pas un échange entre appareils indépendants. La synchronisation réelle reste au bloc prévu pour elle.

### 4. Inventaires physiques
- Périmètres : complet, catégorie, marque, zone, partiel ou ciblé.
- Comptage séparé du disponible, de la quarantaine et de l’à-statuer. Réservations et transit restent suivis par les dossiers de transfert et ne sont pas ajustés librement par cet inventaire.
- Brouillon persistant, saisie ligne par ligne, motif, révision, validation ou annulation.
- Un mouvement intervenu depuis le relevé impose un nouveau comptage explicite avant validation. Les contrôles de conflit sont réalisés avant les écritures d’ajustement.
- Les manquants validés quittent leur état d’origine et ouvrent un dossier à statuer. La perte ne sera confirmée que par une décision autorisée distincte.
- Un écart sur une quantité déjà à statuer ne peut pas écraser les dossiers ouverts : il faut les traiter puis recompter.
- Les deux anciens parcours de comptage ont été alignés sur cette règle des manquants. Ces deux changements métier sont explicitement recensés dans evidence/BLOC05/reviewed-command-sha256.json ; les références historiques sont conservées.

## Interface et continuité
- Écran Stock : États, À statuer, Transferts, Inventaires.
- Assistant de transfert progressif, multi-lignes, contrôles et récapitulatif avant demande.
- Composants Opaline existants réutilisés ; les composants et dialogues graphiques protégés sont inchangés. Cela ne remplace pas une comparaison visuelle native sur téléphone et tablette.
- Consultation détaillée antérieure conservée. Les états de travail appartiennent à la session et sont effacés au verrouillage/changement de session.
- Les mutations passent par le mécanisme transactionnel, autorisé et idempotent existant. Les identifiants d’opération sont conservés dans les formulaires pour éviter les doubles validations.

## Vérifications réellement exécutées
- **282 tests d’outillage distincts réussis**, en lots documentés, dont **47 nouveaux tests du Bloc 5**.
- Les 47 nouveaux tests comprennent 25 tests de schéma, 16 contrôles d’intégration, 5 migrations chiffrées vers v6 et un test JVM exécutant 30 scénarios de la politique de stock de production.
- Préparation des SQL littéraux et contrôle des paramètres ; analyse grammaticale des sources Kotlin, y compris les nouveaux scénarios Android.
- Migrations chiffrées v1, v2, v3, v4 et v5 vers v6, conservation des données antérieures, intégrité et clés étrangères.
- Conservation des contrôles antérieurs de sécurité, session, achats, ventes, caisse, catalogue, coûts et interface.
- Les deux échecs initiaux de garde historique correspondaient aux deux modifications de comptage voulues. Ils ont été résolus par une revue explicite des empreintes, sans supprimer les tests ni réécrire les anciennes références. Les journaux initiaux et les reprises sont inclus.
- **13 nouveaux scénarios Android du dépôt chiffré sont fournis, non exécutés.** Ils couvrent initialisation, expiration, décisions, contournements, réservation, annulation, transfert partiel, incidents et inventaires.

## Ce qui n’est pas validé
Aucun APK n’a été produit ou validé. La tentative de lancement du wrapper a constaté l’absence de gradlew dans le projet ; l’environnement ne dispose pas non plus de compilateur Kotlin ni d’adb. Les tests de syntaxe et SQL ne constituent pas une compilation Kotlin/Compose.

Il reste à compiler dans l’environnement Android prévu, exécuter les tests instrumentés et la recette téléphone/tablette, puis corriger tout écart constaté. Le paquet n’est pas présenté comme une application finale ou une version de production validée.

## Fichiers et reprise
- README.md / LIRE_EN_PREMIER.md : entrée active et statut de la remise.
- RAPPORT_BLOC_5.md : ce rapport.
- RECETTE_BLOC_5.md : scénarios de validation native à exécuter.
- PROJECT_MASTER_BLOC_5.md : point de contrôle cumulatif, décisions et limites.
- evidence/BLOC05 : résultats, journaux, empreintes de revue et conservation graphique.
- MANIFEST_SHA256_BLOC_5.txt : empreintes du contenu de cette remise.

**Prochain bloc fonctionnel prévu : Bloc 6, ventes et clients complets.** Le Bloc 5 est remis en sources ; sa clôture native reste conditionnée à la compilation et à la recette Android. Les réserves de validation ne sont pas effacées en passant au bloc suivant.
