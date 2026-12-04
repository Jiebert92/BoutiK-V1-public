# Recette Android du Bloc 4 · fournie, non exécutée

La réussite des tests Linux/JVM/SQL ne coche pas ces scénarios. Utiliser une base de test, conserver les versions de l’environnement et les captures de la même révision des sources.

1. Migrer une base de chacune des versions 1 à 4 vers 5. Vérifier produits, saisies natives, factures, mouvements, audits et chiffrement. Aucune charge ni coût ne doit être inventé.
2. Créer deux lignes d’achat de valeurs différentes. Répartir un frais de transport par valeur, puis tester poids, volume, cartons, quantité homogène et affectation directe. Vérifier somme exacte et fraction source.
3. Répartir 1 F entre trois lignes égales : résultat déterministe au plus fort reste. Rejouer le même identifiant d’opération : une seule allocation.
4. Refuser base nulle, quantité négative, unités incompatibles, prix d’achat inconnu et cible d’un autre magasin.
5. Publier CD1 sur quantité acceptée, commandée et manuelle. Vérifier le caractère prévisionnel de la quantité commandée et la justification des refus/pertes. Ajouter un frais tardif : ancienne version inchangée, nouvelle publication nécessaire.
6. Annuler une source pour le futur : historique conservé. Tenter de la compter à nouveau en exploitation sous la même référence : refus.
7. Saisir budget et charges réelles séparément. Vérifier que K budget ne prend pas les charges réelles et inversement. Tester une charge chevauchant partiellement l’horizon : refus explicite, pas d’omission silencieuse.
8. Répartir une charge commune entre deux établissements de la même société. Vérifier autorisations de chaque cible, total des parts et absence de double comptage à l’origine. Tester cible interdite et autre société : aucune écriture partielle.
9. Simuler K et l’impact CC2, puis modifier une charge avant publication : la publication doit demander un nouveau calcul. Publier une référence : aucun prix ne change.
10. Vérifier horizon court, base nulle, charges inconnues et charges explicitement nulles. Contrôler K observé et seuil en points de pourcentage sans remplacer K de référence.
11. Reproduire l’exemple 15 000 F, K 20 %, CC2 estimé 18 000 F, majoration 30 %, prix conseillé 23 400 F. Vérifier prix propriétaire distinct et arrondi séparé.
12. Simuler un prix : catalogue inchangé. Appliquer explicitement le prix décidé aujourd’hui : seul l’article courant change, les factures passées restent identiques. Tester refus pour profil sans droit de publication/catalogue.
13. Simuler CMP, FIFO et couche spécifique sur des couches de coûts différents. Vérifier absence de consommation de stock et conservation des entrées lors de l’enregistrement d’une valorisation. Ne pas interpréter ce résultat comme un coût historique de vente.
14. Clôturer une période terminée : instantané et empreinte conservés. Tenter charge rétroactive, annulation d’une source close et référence rétroactive : refus. Vérifier qu’un instantané clos reste reproductible après de nouvelles versions futures.
15. Tester propriétaire, gérant, vendeur, employé et profils personnalisés. Les coûts ne sont pas visibles par défaut aux trois derniers rôles. L’autorisation ordinaire reste liée au magasin de la session.
16. Tourner l’appareil au milieu de chaque assistant ; ouvrir le clavier, agrandir le texte, utiliser le lecteur d’écran. Vérifier smartphone/tablette, portrait/paysage et thèmes de la charte verrouillée.
17. Verrouiller pendant un calcul ou une commande puis connecter un autre utilisateur. Aucun brouillon, coût ou résultat de l’ancienne session ne doit réapparaître.
18. Vérifier que les rapports commerciaux antérieurs restent accessibles. Tester des volumes importants ; la pagination visuelle ne qualifie pas à elle seule les performances.
19. Exécuter les tests instrumentés fournis, dont CostRepositoryTest. Les dates fixes de ces scénarios supposent une horloge de test compatible avec les périodes 2025/2026.

Aucun calcul fiscal automatique, aucun paiement analytique fictif et aucune réécriture silencieuse des prix ou historiques ne doivent être introduits.
