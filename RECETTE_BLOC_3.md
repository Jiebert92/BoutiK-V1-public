# Recette du Bloc 3 à exécuter sur Android

Statut : fournie, non exécutée ici. Ne pas cocher ces scénarios sur la seule base des tests SQL/JVM.

1. Créer une catégorie, une sous-catégorie, puis tenter une boucle : refus sans modification.
2. Créer un produit sans marque/modèle/segment ; vérifier l’unité de base et le prix. Rechercher une appellation accentuée et son équivalent sans accent.
3. Ajouter un prix spécifique, modifier le prix produit, puis revenir à l’héritage. Vérifier les prix proposés en vente et l’absence de recalcul des factures existantes.
4. Préparer une variante puis annuler son premier achat : aucune variante persistée. Refaire et confirmer : variante et achat présents ensemble. Épuiser le stock : variante conservée.
5. Ajouter carton=12 pièces et palette=10 cartons via l’équivalence de base 120 pièces. Acheter 2 palettes + 3 cartons : 276 pièces, avec les deux saisies originales consultables.
6. Modifier le carton à 24 pour le futur : l’ancien achat reste à 276 pièces et garde ses équivalences d’origine.
7. Déclarer une estimation : validation bloquée. Saisir un rendement observé et un motif : validation possible, sans arrondi silencieux.
8. Créer deux fournisseurs et plusieurs articles dans un même lot ; mélanger une commande suivie et un achat direct. Vérifier filtre, nom, note et historique fournisseur.
9. Commander 10 pièces, recevoir 6 dont 4 acceptées, 1 refusée, 1 à décider. Vérifier 4 disponibles ; décider ensuite sur la pièce en attente. Tenter une surréception et une partition incohérente.
10. Acheter et réceptionner directement ; provoquer une erreur : aucun lot/achat/réception partiellement validé.
11. Réceptionner un article expiré : impossible de le rendre vendable ; refus ou mise à décider possibles selon le constat.
12. Archiver article, famille, fournisseur et conditionnement ; vérifier historique conservé, nouveaux achats bloqués et réactivation possible.
13. Rattacher volontairement un achat historique à un fournisseur : nom libre et saisie native d’origine inchangés, coût inconnu non remplacé par zéro.
14. Tester un profil réception uniquement : réception autorisée, achat et contacts fournisseurs interdits. Tester un autre magasin : aucune donnée ni mutation intermagasin.
15. Tourner l’appareil au milieu de chaque assistant ; verrouiller pendant une opération ; reconnecter un autre utilisateur. Aucun brouillon ni résultat sensible de la session précédente ne doit réapparaître.
16. Double-toucher Confirmer, simuler un échec d’affichage après succès : une seule opération métier.
17. Mettre à jour des bases réelles v1, v2 et v3 vers v4, puis vérifier ventes, factures, audits, quantités et chiffrement.
18. Vérifier les six thèmes et les formats smartphone/tablette, portrait/paysage, clavier ouvert, texte agrandi et navigation clavier/lecteur d’écran. Comparer les nouveaux écrans à la charte verrouillée.
19. Tester un catalogue volumineux et mesurer le chargement complet ; la pagination visuelle seule ne qualifie pas les performances.

Exécuter également les tests instrumentés fournis, dont CatalogRepositoryTest. Conserver résultats, versions de l’environnement et captures de la même révision des sources.
