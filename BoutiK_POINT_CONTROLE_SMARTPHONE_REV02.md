# BoutiK | Point de contrôle smartphone, révision 02

Base cumulative : le correctif smartphone précédent et tous ses fichiers sont conservés. Le dossier technique v6.2 reste une référence ; son prompt historique n’est pas appliqué. Révision partielle non qualifiée sur appareil, sans migration du schéma ni changement de version de l’application.

## Nouveaux raccordements

- **Caisse → Dépenses courantes** : carte Afficher/Réduire, compte des dépenses de la session et ajout par catégorie (transport, fournitures, entretien, livraison, autre). En l’absence d’espèces disponibles, l’ajout est désactivé ; le moteur revérifie le plafond au moment du débit. Le vendeur ne voit pas les charges générales par ce chemin. Le droit `cash.use` combiné à `cash.read` autorise actuellement la saisie ; pas de nouveau droit individuel pour cette fonction.
- **Caisse → Coûts** : le même enregistrement crée une charge d’exploitation réelle, un paiement classé espèces et un mouvement du tiroir dans la transaction existante. Aucune modification du registre de trésorerie du magasin pour ces paiements depuis le tiroir. Les données sont rattachées à la session et à la boutique ; le flux n’est pas une vente ni un prélèvement ajouté après coup à la clôture.
- **Coûts → Dépenses réelles** : deux cartes repliables distinguent dépenses courantes et autres charges d’exploitation, avec leurs totaux. La carte des charges communes d’approvisionnement n’a pas été modifiée.
- **Clôture → Alertes** : le total des dépenses courantes déjà déduites est affiché au comptage. Un écart positif ou négatif reste un écart, jamais une vente générée. Le propriétaire du périmètre voit le comparatif par moyen et le motif dans À traiter. Il utilise le traitement d’alerte existant avec motif journalisé. Le statut traité est conservé même si un autre rôle ouvre ses alertes. Pas de transfert automatique du tiroir vers la trésorerie en fin de session.
- **Première connexion employé** : le mot de passe permanent peut être accompagné d’un NIP personnel. Le mot de passe temporaire est contrôlé et le NIP validé avant la transaction commune. Une fois les deux enregistrés, l’employé se reconnecte avec celui de son choix. Le NIP utilise les mêmes règles et le stockage protégé existants.

## Qualification

- 90 tests ciblés réussis, avec 705 sous-tests. Le nouveau test SQL importe les schémas de production, injecte des données de test et exécute les requêtes de production d’agrégation : 20 000 de fonds moins 3 000 de dépenses donnent 17 000 attendus ; une autre session ou boutique ne modifie pas le total ; une insertion après clôture est refusée par le schéma. Les autres contrôles nouveaux sont des contrôles du code source. Le journal de test est dans `verification/smartphone_suite_tests.log`.
- Compilation Kotlin non démarrée : le wrapper attend Gradle 9.1.0, l’hôte de téléchargement n’est pas résolu dans l’environnement. Aucun APK produit, aucune recette Android. Voir `verification/smartphone_suite_build.log`.
- Dans Android Studio, ouvrir `android-client`, compiler avec `./gradlew :app:assembleDebug` puis vérifier : caisse à zéro avant vente ; fonds 20 000, dépense 3 000 ; charge visible côté propriétaire, attendu 17 000 ; comptage 16 000, alerte de −1 000 et acquittement ; dépense supérieure au solde refusée ; NIP facultatif à la première connexion et reconnexion par les deux modes.

## Demandes non closes

Activation biométrique sur l’écran de connexion après authentification BoutiK, cartes équipe à demi-photo (caméra/repositionnement/retrait), pièces d’identité multiples avec stockage protégé, personnalisation exhaustive des droits à la création, cloisonnement des référentiels avec partage volontaire, clôture par un gérant de la session d’un autre utilisateur, synthèse de liquidité et dettes fournisseur, et validation complète sur smartphone. Les dépenses courantes n’ont pas d’éditeur de réécriture : la procédure de correction existante dans les charges réelles exige de constater un remboursement effectif. La première livraison ne couvrait la boîte d’ajustement que pour commande et achat direct.
