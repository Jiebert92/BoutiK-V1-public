# BoutiK | Point de contrôle cumulatif smartphone, révision 03

Base : BoutiK_smartphone_revision_02.zip. Sources cumulatives et schéma inchangé. Pas de requalification d'Android sur cet environnement.

## Livré dans le code

- **Caisse supervisée** : dans Ma caisse → Caisses de l’équipe, le propriétaire ou le gérant, muni des droits de lecture et clôture, voit les autres sessions ouvertes disponibles dans la base de la boutique active. Le moteur revérifie le rôle, la boutique et l’état ouvert, puis recalcule les montants attendus lors de la transaction. L'historique identifie la personne qui clôture, le titulaire et le caractère supervisé. La déclaration d’écart et l’alerte propriétaire existantes sont conservées. Pas de synchronisation ajoutée entre appareils distants.
- **Autorisations à la carte** : à la création, le profil personnalisé part sans droit. Dans Gérer les accès, il est possible de partir d’un profil existant et d’ajuster ses droits sans changer le profil standard. Le profil privé est propre au couple personne/boutique, non réassignable comme profil partagé. Les droits avant/après sont journalisés et les sessions du membre sont révoquées après un changement. Les groupes sont repliables avec interrupteurs et aide par droit. L’accès propriétaire reste protégé.
- **Trésorerie et dette** : la synthèse de la boutique combine le solde de son registre de fonds et les dettes individuelles positives du registre fournisseur existant. Les avances d’un fournisseur ne réduisent pas la dette envers un autre. Le montant « après dettes fournisseurs » est une simulation ; il ne double ni les débits ni les écritures fournisseur, et ne constitue pas un bilan comptable complet. Le détail est repliable.

## Vérifications et limites

93 tests ciblés et 710 sous-tests réussis. Le nouveau test SQLite exécute la requête de production sur des sessions de test (autre boutique, caisse close et propre session exclues). Les contrôles nouveaux concernant les droits privés et la synthèse vérifient le raccordement des sources. Gradle 9.1.0 n’a pas pu être téléchargé : l’hôte n’est pas résolu, et aucun test Android/Compose ni APK ne peut être attesté. Journaux dans `verification/smartphone_rev03_*.log`.

Recette Android après ouverture du dossier `android-client` : construire via `./gradlew :app:assembleDebug` ; vérifier clôture d’une autre caisse et refus interboutique ; changer un droit d’un employé dans A et vérifier qu’il reste inchangé dans B ; créer deux dettes et une avance fournisseur et vérifier que l’avance n’annule pas une dette ; revérifier la révision 02 sur les dépenses et le NIP.

## Non livré

Activation biométrique depuis la connexion, fiches d’équipe avec demi-photo/caméra/cadrage/retrait et pièces d’identité protégées, audit et partage volontaire des référentiels entre boutiques, et validation complète sur appareil. Le parcours de clôture supervisée ne traverse pas des bases locales distinctes. Ne pas traiter ce paquet comme une livraison fonctionnelle finale ni comme une compilation confirmée.
