# BoutiK 0.7.0 | Transferts et journal

Sources cumulatives depuis la 0.6.9, code 80. Livraison pour recette, pas de déploiement. Volet latéral, barre haute, schéma et règles de stock inchangés.

## Appliqué
- Stock → Transferts : recherche locale par référence ou magasin et filtre par état, sur les transferts déjà chargés par le module. Carte compacte avec référence, trajet et état; ⓘ sélectionne la fiche existante.
- ⋮ → Annuler le transfert : action réservée au magasin d’origine autorisé pour un transfert demandé ou accepté. L’écran demande un motif avant de lancer la commande existante. Le dépôt continue à vérifier l’origine, la révision et l’état avant de libérer la réservation; aucune annulation d’un transfert expédié par ce chemin. Acceptation, refus, expédition et réception restent accessibles dans la fiche selon les droits existants.
- Réglages → Journal des modifications : le filtre Transferts regroupe les événements disponibles de demande, réponse, annulation, expédition, réception et incident, avec des libellés lisibles. Le périmètre demeure l’établissement actif et le propriétaire autorisé; filtre de date et pagination sont conservés.

## Vérification
- 58 contrôles locaux réussis. Le nouveau test SQLite exécute la requête du dépôt pour vérifier le filtrage par établissement, date, événements et curseur. Un contrôle statique vérifie que l’annulation de la carte passe par le dépôt et ses gardes existantes. Ce n’est pas une recette de stock sur appareil.
- `:app:assembleDebug` bloqué avant compilation au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucun APK ni essai Android. Projet : `Opaline_DEV/android-client`.
- ZIP vérifié et identique au contenu de l’enveloppe HTML. Les rapports précédents sont conservés dans le ZIP.

## Recette prioritaire
Demander un transfert entre deux magasins de test, le retrouver par référence, l’ouvrir via ⓘ puis l’annuler depuis ⋮ avec motif. Vérifier le retour du stock réservé à l’état approprié et la trace du journal. Comparer avec un transfert déjà expédié et un compte sans droit d’envoi : l’action Annuler ne doit pas être proposée.

## Reste ouvert
Compilation et recette Android, harmonisation des derniers formulaires spécialisés et généralisation des retraits journalisés aux autres entités et brouillons. Cette livraison n’est pas la clôture de la refonte globale.
