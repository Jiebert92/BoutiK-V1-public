# État actif · Bloc 7

Sources cumulatives v0.0.24-BLOC07, base v8. Voir RAPPORT_BLOC_7.md pour couverture et réserves. Qualification Android ouverte ; prochain périmètre Bloc 8.

---

# État actif

Bloc 6 livré en sources ; qualification Android ouverte. Prochain périmètre : Bloc 7, métiers. Voir PROJECT_MASTER_BLOC_6.md.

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

# Lire en premier · Livraison source du Bloc 4

Version cumulative : 0.0.21-BLOC04. Base commerciale : 5. Ouvrir android-client dans l’environnement Android prévu.

Lire RAPPORT_BLOC_4.md, RECETTE_BLOC_4.md et PROJECT_MASTER_BLOC_4.md. Le moteur, les données et les parcours analytiques sont raccordés. 235 tests d’outillage distincts réussis ; 25 nouveaux tests Android fournis, non exécutés. Pas d’APK, de compilation Android ou de recette native validés ici.

Les valorisations CMP/FIFO/spécifique portent sur les couches actuellement présentes et peuvent être figées. Elles ne constituent pas une comptabilisation automatique du coût de chaque vente passée ni une reconstruction de stock historique. La base CD1 de K reste déclarée et justifiée.

Les statuts des anciens rapports et manifestes sont historiques. MANIFEST_SHA256_BLOC_4.txt est le manifeste de cette remise.

## Document antérieur conservé pour continuité

# Lire en premier · Livraison Bloc 3

Le projet cumulatif courant est la version source 0.0.20-BLOC03. Lire d’abord RAPPORT_BLOC_3.md, PROJECT_MASTER_BLOC_3.md et RECETTE_BLOC_3.md. Le catalogue préparatoire est désormais activé dans la base commerciale version 4 et raccordé aux parcours.

184 tests distincts réussis dans les groupes exécutés ; aucune compilation Android, aucun APK et aucune recette native validés ici. Les tests instrumentés sont fournis, non exécutés. Les états d’avancement des documents antérieurs sont historiques et ne remplacent pas ce point de reprise.

## Document antérieur conservé pour continuité

# Feuille de route après la remise Bloc 2

1. Bloc 2 : sources cumulatives remises ; validation Android différée explicitement, pas d’acceptation utilisateur présumée.
2. Bloc 3 : catalogue et approvisionnements.
3. Bloc 4 : coûts, valorisation et prix.
4. Bloc 5 : stock complet et transferts.
5. Bloc 6 : vente, caisse et comptes complets.
6. Bloc 7 : particularités des cinq métiers, sous-ensembles de travail internes sans livraison partielle imposée.
7. Bloc 8 : pilotage, alertes et échanges.
8. Bloc 9 : continuité, sauvegarde/restauration, licences, administration et synchronisation ; recette globale.

Aucun travail en arrière-plan n’est planifié. Les anomalies de recette du Bloc 2 restent prioritaires lorsqu’elles sont connues.
