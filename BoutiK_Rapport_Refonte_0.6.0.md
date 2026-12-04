# BoutiK 0.6.0 | Refonte UX inspirée de la maquette approuvée

Version des sources : 0.6.0-REFONTE-UX, versionCode 70, sur le projet complet 0.5.4. Le statut reste **version de recette**, pas une 1.0 qualifiée. Pas de changement de schéma ni de remplacement des moteurs de stock, de conversion, de paiement et de coût.

## Appliqué dans le code Android

- **Navigation principale :** le composant du volet et de la barre d'application est conservé à l'identique. La loupe, le cadenas et les alertes restent dans la barre du haut selon les droits existants. Aucune navigation du bas issue de la maquette n'est introduite. Les fenêtres modales existantes restent des fenêtres modales.
- **Bienvenue et déverrouillage :** retour des hauteurs d'origine du panneau de marque sur smartphone (196 dp avant configuration, 232 dp après), avec l'espacement d'origine. Le visuel et les titres sont hors du contenu défilant. Seul le formulaire est compacté; le défilement du formulaire reste possible si le clavier ou la taille du texte réduit la hauteur disponible.
- **Approvisionnement :** action principale verte, quatre tuiles avec compteurs dérivés des lignes/commandes, Achat direct séparé, étapes Lot et fournisseur, Articles puis Paiement. L'écran de réception présente les métriques par conditionnement lorsque le code dispose d'une conversion exacte.
- **Lot :** numéro séquentiel réservé dès la confirmation de Créer le lot, via le compteur existant. L'identifiant de brouillon rend la réservation idempotente. Aucun lot vide n'est écrit dans la table des lots; le premier enregistrement durable reste atomique avec les articles et reprend le même numéro. Les références réservées mais abandonnées ne sont pas redistribuées. Carte limitée au numéro, au libellé facultatif et à la date effective.
- **Cartes et actions :** bouton Choisir permanent, + adjacent, détails par i, menu ⋮ sur lot, fournisseur, articles et charges. Charges communes repliables avec total toujours visible. L'article peut être retiré du brouillon; cela ne supprime pas sa fiche produit. Les charges publiées passent par la commande existante de retrait motivé.
- **Fournisseur :** le propriétaire peut supprimer de la sélection depuis le i ou le menu ⋮. Le dépôt vérifie le rôle, archive la fiche et enregistre un instantané de la fiche et de son profil dans l'audit; pas de suppression en cascade des commandes.
- **Catalogue :** réutilisation des miniatures locales déjà incluses, vignette par catégorie et icône de repli. Combinaisons de la même fiche affichées dans l'éditeur et choix conservé; les autres combinaisons restent accessibles via Choisir. Sections J’achète en / Je vends en. Le type de conditionnement créé devient réutilisable dans le référentiel; le ratio reste lié à son article ou sa variante. Les valeurs d'exemple de la maquette ne sont pas importées comme données réelles.
- **Réglages → Journal des modifications :** réservé au propriétaire et limité à l'établissement actif côté dépôt. Il lit le journal métier existant, avec pagination, date, auteur et i pour afficher les champs métier autorisés avant/après. Le nom de la session est affiché pour ses actions; les autres auteurs sont encore affichés par identifiant.

## Non déclaré terminé

- La présentation reprend les principes et l'organisation de la maquette, sans promesse de reproduction pixel à pixel. Il reste à valider le rendu sur téléphone et tablette, et à généraliser les composants dans les autres modules. L'édition Variante/Conditionnement reste intégrée à la fiche article, pas un écran indépendant pour chacune de ces sous-étapes.
- Le journal couvre les événements déjà écrits dans le journal métier. La journalisation exhaustive de chaque retrait transitoire de brouillon et des actions d'accès, ainsi que l'affichage du nom de chaque auteur, ne sont pas finis.
- L'archivage fournisseur est raccordé au parcours; la même commande de suppression n'est pas ajoutée universellement à tous les lots publiés, produits, variantes, collections et référentiels. Les dépendances historiques restent protégées. Ne pas traiter la disparition d'une sélection comme une suppression du catalogue.
- Miniatures existantes réutilisées, pas de nouveau catalogue de photos par article. Les pastilles de couleur par variante, les prix de vente propres à chaque conditionnement et la présentation commerciale du conditionnement sur facture restent en dehors de cette livraison.

## Vérification

- 30 tests locaux ciblés réussis (moteur Java, schémas SQLite et vérifications statiques). Le composant de navigation principal a été comparé à la base et est inchangé. Le chemin de réservation ne publie pas de lot vide. ZIP contrôlé et enveloppe HTML identique au ZIP.
- `:app:assembleDebug` bloqué avant compilation : `UnknownHostException: services.gradle.org`. Aucun APK ni capture d'un écran Android exécuté. Aucune revue indépendante par sous-agents n'est revendiquée.
- Premier essai : ouvrir `Opaline_DEV/android-client` avec JDK 17 et SDK 36. Créer un lot sans libellé, noter le numéro, fermer et reprendre le brouillon, puis enregistrer avec une variante et deux conditionnements. Vérifier le numéro identique, la navigation haute, les menus ⋮ et le journal après retrait d'un fournisseur d'essai.

## Fichiers modifiés

- `build.gradle.kts`
- `AccessScreens.kt`
- `CatalogScreens.kt`
- `CommerceQuery.kt`
- `LocalCommerce.kt`
- `MainActivity.kt`
- `OpalineSettings.kt`
- `PurchaseWorkspaceComponents.kt`
- `SupplyJourney.kt`
- `SupplyJourneyState.kt`
- `JourneyVisuals.kt`, `ChangeLogPanel.kt` : nouveaux composants.
