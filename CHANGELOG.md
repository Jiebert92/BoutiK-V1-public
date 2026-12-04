# État actif · Bloc 7

Sources cumulatives v0.0.24-BLOC07, base v8. Voir RAPPORT_BLOC_7.md pour couverture et réserves. Qualification Android ouverte ; prochain périmètre Bloc 8.

---

# 0.0.23-BLOC06

Ventes et comptes intégrés ; migration additive v7 ; avances, négociation, retours, réservations et fournisseurs. Corrections finales de statut et partage de facture. Voir RAPPORT_BLOC_6.md.

# Point de contrôle actif · Bloc 5

## État de reprise prioritaire
- Livraison source active : **0.0.22-BLOC05** ; base commerciale **v6**.
- Bloc 4 conservé. Bloc 5 : stock, risques, initialisation, transferts et inventaires raccordés en sources.
- 282 tests d’outillage distincts réussis ; 47 nouveaux tests, dont un test JVM à 30 scénarios ; 13 nouveaux scénarios Android fournis, non exécutés.
- Aucune compilation Android, aucun APK ni recette téléphone/tablette validés ici. L’absence de wrapper exécutable et d’environnement Android est documentée. Ne pas transformer ce statut en « terminé en production ».
- Charte Opaline verrouillée conservée ; composants et dialogues protégés inchangés. Toute nouvelle fenêtre reste dans cette charte.
- Règle de perte : constat → isolement à statuer → décision autorisée ; pas de perte automatique sur simple constat ou péremption.
- Transfert : demande/réservation → acceptation → expédition/transit → réception contrôlée partielle ou totale. Sous-lots et coûts connus d’origine conservés ; prix de vente destination inchangé.
- Portée actuelle des transferts : magasins de la même société dans la même base locale chiffrée. Aucune synchronisation multi-appareils prétendue.
- Inventaire : disponible, quarantaine et à-statuer séparés. Réservations/transit suivis par les dossiers de transfert. Les manquants ouvrent un risque, les écarts à-statuer imposent traitement et recomptage.
- Expiration : blocage de vente conservé ; isolement initial automatique si date dépassée ; isolement ultérieur explicite dans Stock, sans tâche planifiée Android à ce stade.
- Deux commandes antérieures modifiées de façon voulue : countStock et finishInventory. Revue et empreintes dans evidence/BLOC05 ; anciennes références préservées.
- Prochain bloc fonctionnel prévu : **Bloc 6, ventes et clients complets**. La validation native du Bloc 5 reste ouverte et doit être suivie, sans refaire les décisions verrouillées.

Lire RAPPORT_BLOC_5.md et RECETTE_BLOC_5.md avant toute reprise. Les anciens statuts ci-dessous sont historiques ; cet en-tête prévaut.


## Historique conservé

## 1. Travail effectué
### Protection pendant les écritures commerciales
Le contrôle d’accès initial ne suffisait pas à définir l’ordre d’une révocation concurrente avec une transaction déjà en cours. SessionTransactionBoundary.java maintient désormais le même verrou que le dépôt d’accès pendant l’ensemble de la commande commerciale. Les opérations d’administration du même dépôt sont synchronisées sur ce verrou.
Le point d’entrée command() et l’enregistrement de brouillon passent par cette frontière. L’autorisation et les règles métier restent vérifiées à l’intérieur. En production, la construction du dépôt exige maintenant à la fois un contrôleur de session et une frontière transactionnelle ; l’exception de test reste limitée au mode débogage et à une base de nom distinct.
L’ordre de verrouillage est documenté : dépôt commercial, puis dépôt d’accès. Le dépôt d’accès ne doit jamais appeler le dépôt commercial sous son verrou. Cela évite d’introduire une inversion de verrouillage dans les chemins actuels.

Sémantique retenue : une transaction entrée avant la révocation peut se terminer ; la révocation attend sa sortie. Une transaction entrant après la révocation est refusée avant son écriture. Ce n’est ni une annulation rétroactive ni une transaction distribuée entre les deux bases. La garantie porte sur le processus local et l’instance de dépôt d’accès partagée par l’application ; elle n’est pas étendue à un autre processus ou à un autre appareil.

### Verrouillage de l’interface
Un jeton actif volatile est effacé immédiatement lors du verrouillage, sans attendre la file de travail du dépôt d’accès. Les nouvelles commandes et celles encore en attente sont refusées lorsqu’elles vérifient ce jeton. Les transactions déjà engagées conservent la sémantique ci-dessus. L’écran ne peut toujours pas être rouvert par un résultat tardif, grâce à la protection ajoutée en CP-BLOC02A.

### Journal de sécurité avant/après
Les changements de rattachement, de profil personnalisé, d’activation de compte et de paramètres d’établissement enregistrent désormais des états avant/après structurés, avec auteur, établissement, cible, date et motif.
Aucun mot de passe, sel, vérificateur ni jeton de session n’est ajouté aux instantanés. Les événements de changement de mot de passe ne conservent que l’action, pas le secret.
L’écran Historique reste compact : titre lisible, date et motif, puis détail dépliable. Les champs avant/après sont traduits en libellés compréhensibles plutôt qu’affichés uniquement en JSON. Les identifiants techniques restent consultables dans le détail pour la traçabilité.
Les événements anciens n’ont pas d’état avant/après reconstitué artificiellement : l’interface indique que le détail n’était pas enregistré.

## 2. Migration et conservation des données
La base d’accès passe de la version 1 à la version 2. La migration ajoute seulement deux colonnes before_state et after_state à security_events, avec valeur vide explicite pour les événements historiques. Aucun compte, vérificateur, rattachement, établissement ni événement existant n’est supprimé ou réécrit.
Le schéma commercial reste en version 3. Identifiant d’application, noms de bases et identifiants historiques sont conservés.
Le fichier access_migration_1_2.sql est exécuté par SQLiteOpenHelper lors d’une mise à jour. La migration est testée ici sur SQLite Python ; son test Android réel est fourni mais non exécuté.



## Remise Bloc 2 · 21 novembre 2026 · version 0.0.19-BLOC02

Instruction actualisée : le propriétaire autorise explicitement la livraison sans validation Android locale. Cette autorisation remplace le blocage de remise lié à l’APK, pas les exigences de sincérité ou de conservation des données.

Les sources livrées regroupent l’architecture commerciale et son état de session, les formulaires conservés après erreur/rotation, l’organisation et les accès, le PIN personnel, la récupération du propriétaire et le chiffrement des deux bases par SQLCipher. La migration exporte vers un candidat chiffré, vérifie intégrité/schéma/version/contenu, engage atomiquement la bascule puis retire logiquement l’ancien fichier en clair. Les clés de base sont aléatoires, distinctes et enveloppées par Keystore. Pas de base vide recréée en cas de clé/fichier manquant.

Preuves de remise : 136 tests sources/SQL/outillage réussis, dont 10 tests SQLCipher réels sous Linux ; 43 contrôles JVM de sécurité séparés réussis ; 34 fichiers Kotlin sans erreur de grammaire. 101 tests Android fournis mais non exécutés. Aucune compilation, aucun APK, aucune recette native ou acceptation utilisateur revendiqués.

Source de reprise : cette archive Bloc 2. Lire RAPPORT_BLOC_2.md et evidence/BLOC02/BLOC02_STATUS.json. Les notes internes antérieures décrivent les étapes historiques, pas le statut final de cette remise. Les réserves natives sont dans RECETTE_BLOC_2.md. Aucun Bloc 3 commencé.


## 0.0.20-BLOC03 · 21 novembre 2026
Catalogue, variantes avec premier achat atomique, conversions exactes/observées, fournisseurs, lots multiarticles/multifournisseurs, achat direct/suivi, réception et migration additive v4 raccordés. Voir RAPPORT_BLOC_3.md. 184 tests distincts réussis ; validation Android non exécutée.


## 0.0.21-BLOC04
Moteur de coûts exact, allocations directes et communes, CD1 versionné, budget/réel séparés, K simulé puis publié, prix explicite, valorisations analytiques et clôtures raccordés. Migration additive v5. 235 contrôles distincts réussis ; qualification Android ouverte. Voir RAPPORT_BLOC_4.md.
