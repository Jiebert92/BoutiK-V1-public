# BoutiK | Point de contrôle cumulatif : correctif smartphone partiel

**Base** : projet fourni BoutiK.V1.1, checkpoint interne 0.9.4-T56. Dossier v6.2 lu comme référence de cadrage ; le prompt maître historique n’est pas appliqué. Aucun changement de schéma ni de version d’application. Le checkpoint précédent reste disponible et n’atteste pas cette révision.

## Implémenté dans les sources

1. **Ouverture de caisse** : zéro reste valide et ne déclenche pas de transfert. Le transfert positif lit les espèces de la boutique active et garde le contrôle transactionnel en cas de changement concurrent. Le fonds apporté au tiroir est distinct du transfert et ne crée ni vente ni bénéfice. Un transfert de 20 000 diminue la trésorerie espèces de ce magasin de 20 000 et augmente le fonds caisse de 20 000. Un fonds externe n’est pas un dépôt dans le registre de trésorerie.
2. **Approvisionnement** (commande et achat direct via SupplyJourney) : contrôle du solde boutique/moyen avant les écritures et contrôle final sur le débit. En cas d’insuffisance, les choix sont apport, montant disponible plafonné au montant demandé, modifier le montant, ou crédit intégral. Le brouillon reste en place. Le montant proposé doit être validé par le commerçant. Aucun changement implicite de moyen ni débit sans paiement. Le montant de la marchandise alimente le compte fournisseur existant ; le coût d’acquisition avec charges n’est pas confondu avec la dette marchandise. Pour une facture marchandise de 400 000, un paiement de 250 000 laisse 150 000 dus ; 23 000 de charges communes ne changent pas cette dette par elles-mêmes. Une trésorerie globale de 450 000 ne prouve pas qu’il y a 250 000 en espèces : vérifier le moyen et la boutique de l’apport initial.
3. **Trésorerie** : déplacée de Fournisseurs à Mon équipe & mes boutiques → Boutiques. Les soldes sont mis en évidence par moyen. Le bouton d’une autre boutique invite à rouvrir après changement de boutique. L'ajustement à un solde cible écrit un mouvement différentiel motivé (apport/retrait) dans le journal existant ; valeurs avant/après, auteur, boutique et date sont conservés sans écraser les mouvements passés. Les contrôles existants d’accès restent en place.
4. **Paramètres** : retrait du sélecteur de langue visible dans Pays et monnaie, sans supprimer les ressources de traduction ; monnaie hors du sélecteur de pays, notice sous « En savoir plus ».
5. **Connexion** : message d’activation et offre sur l’accueil retirés. Déverrouillage d’un appareil déjà associé et activation après authentification dans Mon compte conservés. Le formulaire de mot de passe temporaire est séparé de la barre d’état avec les marges et insets Android. Aucune activation biométrique avant preuve de l’identité BoutiK.
6. **Équipe** : suppression de la vue redondante qui montrait le seul nom du rôle ; le dialogue existant montre la liste des autorisations du profil attribué ou sélectionné pour la boutique. Pas de nouvelle logique d’attribution individuelle.
7. **Article** : le bouton « i » du parcours d’approvisionnement ouvre le détail de la ligne, les quantités, conditionnements et, si calculable, le stock équivalent.

## Existant conservé, non qualifié sur appareil

La clôture stocke les montants attendus et comptés par moyen, les différences et un motif en cas d’écart. Garder l’écart signé (compté moins attendu), le traiter comme un écart jusqu’à preuve de son origine, et le soumettre à revue du propriétaire avec acquittement journalisé. Ne jamais transformer automatiquement un surplus en vente. Le composant de charges communes n’a pas été modifié.

## Restant à implémenter ou à qualifier

- Activation biométrique sur l’écran de connexion après validation d’un secret BoutiK, et choix du NIP dès la première connexion employé.
- Cartes équipe à demi-photo : caméra, import, cadrage, retrait, menu ; pièces multiples avec contrôle d’accès, chiffrement et export maîtrisé.
- Profil personnalisé à la création et permissions individuelles complètes (interface et moteur), pas seulement consultation et attribution du profil existant.
- Dépenses quotidiennes : saisie, contrôle du disponible physique, ventilation charges d’exploitation, lignes et total de clôture ; généralisation des cartes « Afficher / Réduire » sans retoucher les charges communes. Revue des écarts propriétaire et clôture par un gérant de la session d’un autre utilisateur restent à vérifier et compléter.
- Vérification de bout en bout du cloisonnement clients, fournisseurs, catégories ; partage optionnel et explicite. La trésorerie est déjà filtrée par boutique et moyen dans le registre ; l’agrégation des dettes et le bilan de liquidité restant ne sont pas introduits par ce correctif.
- Les autres parcours de paiement fournisseur ne reçoivent pas cette nouvelle boîte de dialogue.
- Ne pas considérer le paquet comme publié ni l’ensemble des demandes comme clos.

## Qualification

Tests ciblés existants (caisse, accès SQL, NIP, exécution commerce) : 31 réussis, exécutés sur le correctif avant l’ajout du contrôle précoce ; le contrôle de débit transactionnel d’origine reste en place. Aucun test Compose sur appareil. La compilation Kotlin n’a pas démarré : le wrapper attend Gradle 9.1.0, indisponible localement, et la résolution de l’hôte de téléchargement a échoué. Journal : `verification/mobile_patch_checks.log`.

Ouvrir `android-client` dans Android Studio avec le SDK et les dépendances requis (voir son README). Une fois Gradle disponible, lancer `./gradlew :app:assembleDebug` puis vérifier les cas suivants sur smartphone : ouvrir à zéro, transférer 20 000, refuser de transférer plus que disponible et conserver l’option zéro ; achat avec 250 000 espèces disponibles, achat partiel et crédit intégral sans flux monétaire ; ajuster les espèces et relire le journal ; changer de boutique sans réutiliser le premier solde ; toucher « i » et se connecter avec mot de passe temporaire sans chevauchement de barre système.
