# Recette Android B56 : à exécuter, aucun résultat appareil prérempli

## Conditions
- ZIP B56 exact, code 64, schéma 22 ; sauvegarde préalable et données de recette uniquement.
- Noter modèle, version Android, densité, largeur/hauteur en dp, facteur de police, thème, rôle, magasin et version de base.
- Conserver logs Gradle, captures et vidéo des gestes. Ne pas convertir NOT_RUN en PASS sans preuve.

## Matrice appareil
| Profil | Fenêtre indicative | Police | Thèmes | Statut |
|---|---|---|---|---|
| Smartphone portrait étroit | 320 × 640 dp | 1,0 / 1,5 / 2,0 | clair/sombre | NOT_RUN |
| Smartphone paysage bas | 800 × 360 dp | 1,0 / 1,5 | clair/sombre | NOT_RUN |
| Tablette portrait | 800 × 1280 dp | 1,0 / 1,5 | clair/sombre | NOT_RUN |
| Tablette paysage | 1280 × 800 dp | 1,0 / 1,5 / 2,0 | clair/sombre | NOT_RUN |
| Fenêtre redimensionnée | franchir 720/900 dp et 480 dp de haut | 1,0 / 1,5 | clair/sombre | NOT_RUN |

## Salle
1. Créer une salle de recette de 60 tables avec des capacités variées et des groupes, sans modifier une salle réelle.
2. Vue entière : toutes les tables doivent rester atteignables par pan ou liste, sans coordonnée persistée modifiée par le zoom.
3. Zoom 25 %, 100 %, 300 % ; boutons désactivés aux bornes ; rotation conserve le zoom de la même salle.
4. Défilement dans les deux axes et boutons directionnels ; vérifier les bords et le centrage d’une table ciblée.
5. En mode Organiser, déplacer une table et une chaise ; vérifier absence de saut de coordonnées sous zoom et absence de conflit pan/glisser.
6. Rechercher une table dans la liste ; parcourir plusieurs pages ; sélectionner table puis place ; comparer états et groupes au plan.
7. Lecteur d’écran, clavier et navigation tactile : libellés compréhensibles, ordre de focus, cibles 48 dp de la liste, absence de focus piégé.
8. Positionner sans glisser : curseurs X/Y puis enregistrer ; collisions et permissions doivent produire les mêmes refus que le plan.
9. Tester le plan permanent et un arrangement temporaire ; aucun mélange entre les deux.
10. Mesurer temps d’ouverture, fluidité et mémoire avec la salle dense ; aucune mesure de performance n’est préremplie.

## Profil de facture et session
11. Modifier un profil sans enregistrer, tourner l’appareil, revenir : champs et révision initiale conservés.
12. Actualiser une saisie modifiée : confirmation ; annuler garde la saisie, confirmer recharge le profil.
13. Modifier le profil depuis un autre accès : une sauvegarde périmée doit être refusée, pas écraser la nouvelle version.
14. Changer d’utilisateur : aucune donnée du brouillon précédent ne doit être publiée.
15. Ouvrir un document, terminer la session : cache exports/documents nettoyé, original chiffré toujours présent après reconnexion autorisée.

## Quinze parcours obligatoires du mandat
Pour chaque ligne : exécuter avec rôle autorisé puis interdit, compter taps, changements d’écran, retours, ressaisies ; noter résultat, preuve et anomalie. Ces mesures ne sont pas inventées par l’audit de sources.

| # | Parcours | Résultat | Taps / écrans / ressaisies | Preuve |
|---|---|---|---|---|
| 1 | Fournisseur créé depuis Achat → retour Achat | NOT_RUN | À mesurer | À joindre |
| 2 | Produit créé depuis Approvisionnement → sélection | NOT_RUN | À mesurer | À joindre |
| 3 | Achat direct → lot → réception → stock → coût → fournisseur | NOT_RUN | À mesurer | À joindre |
| 4 | Commande → réception partielle → reliquat → réception suivante | NOT_RUN | À mesurer | À joindre |
| 5 | Lot → produit → facture → charge → réception | NOT_RUN | À mesurer | À joindre |
| 6 | Produit → approvisionnement → stock → vente → retour | NOT_RUN | À mesurer | À joindre |
| 7 | Vente → panier → négociation → paiement → facture | NOT_RUN | À mesurer | À joindre |
| 8 | Client → crédit → vente → paiement → relevé | NOT_RUN | À mesurer | À joindre |
| 9 | Fournisseur → commande → paiement → retour → avoir/relevé | NOT_RUN | À mesurer | À joindre |
| 10 | Stock → transfert → sous-lot → réception destination | NOT_RUN | À mesurer | À joindre |
| 11 | Inventaire → écart → À statuer → décision | NOT_RUN | À mesurer | À joindre |
| 12 | Alerte → action corrective → alerte traitée | NOT_RUN | À mesurer | À joindre |
| 13 | Charge configurée → dépense réelle → résultat | NOT_RUN | À mesurer | À joindre |
| 14 | Table → séance → commande → préparation/service → addition → paiement | NOT_RUN | À mesurer | À joindre |
| 15 | Groupe tables/chaises → commande → déplacement → paiement | NOT_RUN | À mesurer | À joindre |

## Données et déploiement
16. Migrer une copie C6 puis B12/B34 vers le schéma 22 ; comparer historiques et montants. B56 n’ajoute pas de migration.
17. Sauvegarder/restaurer sur appareil de recette, documents compris ; vérifier mot de passe, intégrité, isolation de magasin et accès refusés.
18. Rejouer les tests B12/B34 et leurs recettes financières, notamment avances, caisse, dépenses et annulations.
19. Vérifier la traduction partielle connue et les réserves du rapport ; ne pas accepter « anglais complet ».
20. Déploiement uniquement après résolution des blocages et validation explicite du propriétaire du projet.
