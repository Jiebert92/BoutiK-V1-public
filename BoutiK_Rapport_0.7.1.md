# BoutiK 0.7.1 | Inventaires et journal

Sources cumulatives depuis la 0.7.0, code 81. Livraison pour recette. Volet latéral, barre haute, schéma et moteur d’inventaire inchangés.

## Appliqué
- **Stock → Inventaires** : cartes avec état en français et filtre Tous / En cours / Validé / Annulé. ⓘ ouvre la fiche. Le menu ⋮ des inventaires en cours donne accès à l’annulation avec motif, depuis la liste ou la fiche. L’annulation conserve les comptages et n’applique aucun écart au stock.
- **Comptage** : la fiche indique les lignes comptées sur le total et peut n’afficher que les lignes sans comptage. Un zéro saisi est un comptage valide, pas une ligne vide. **Valider les écarts** est désactivé tant que des lignes manquent. Les contrôles existants de révision, de mouvements après relevé et d’écarts restent en vigueur.
- **Réglages → Journal des modifications → Inventaires** : accès aux démarrages, comptages, recomptages, validations et annulations déjà journalisés. Les détails montrent les champs conservés avant/après. La visibilité reste limitée au propriétaire et à l’établissement actif.

## Vérification
- 60 contrôles locaux réussis. Les deux nouveaux contrôles testent la requête SQLite avec établissement, date, événements et curseur, et vérifient statiquement la distinction zéro / non compté et le branchement des actions. Aucun test visuel ou de bout en bout sur appareil.
- `:app:assembleDebug` bloqué avant compilation au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucun APK. Projet : `Opaline_DEV/android-client`.
- ZIP vérifié et identique au ZIP encapsulé en HTML. Les rapports précédents restent dans le ZIP.

## Recette prioritaire
1. Démarrer un inventaire de test. Saisir zéro sur une ligne et laisser une autre vide. Vérifier que le filtre ne garde que la ligne vide et que la validation reste indisponible. Terminer le comptage et vérifier les contrôles d’écart.
2. Annuler un second inventaire avec motif. Vérifier que ses comptages restent consultables, qu’aucun écart n’est appliqué, et que le journal distingue les deux décisions.

## Reste ouvert
Compilation et recette Android, harmonisation des autres formulaires spécialisés et généralisation des retraits journalisés aux parcours non couverts. Cette version ne clôt pas la refonte globale.
