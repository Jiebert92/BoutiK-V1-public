# Spécification fonctionnelle - Moteur de coûts d'exploitation et prix v1.1

**Date :** 20 novembre 2026  
**Statut :** prêt pour spécification détaillée et tests métier  
**Sources :** document maître actif §24-26, registre actif `CST-001` à `CST-006`, PDF *Architecture des Coûts d'Exploitation & Fixation des Prix*.

## 1. Décisions consolidées

- **CD1 - coût direct rendu :** achat net + frais directs nécessaires pour rendre le produit disponible dans l'établissement.
- **CF - charges d'exploitation :** loyer, salaires, énergie, Internet, logiciels, assurances, marketing, entretien et autres charges de structure retenues.
- **K de référence :** rapport entre les CF retenues et la base de coûts rendus retenue sur le même périmètre et le même horizon.
- **CC2 - coût complet estimé :** CD1 + quote-part d'exploitation.
- Le mot **estimé** est obligatoire : l'allocation des charges de structure est une convention analytique, pas un coût physiquement attribuable avec certitude à chaque unité.
- Le prix final appartient au propriétaire; l'application calcule, explique, simule et alerte.

## 2. Formules normatives

Pour un établissement `e` et un horizon de référence `h` :

```text
K_ref(e,h) = Somme(CF retenues de e,h) / Somme(base CD1 retenue de e,h)
QuotePartExploit(article,e) = CD1(article,e) x K_ref(e,h)
CC2_estime(article,e) = CD1(article,e) + QuotePartExploit(article,e)
PrixConseille = CC2_estime x (1 + marge_cible_pct)
```

Alternative de marge :

```text
PrixConseille = CC2_estime + marge_cible_fixe
```

Une politique d'arrondi commercial s'applique ensuite sans modifier le calcul source.

## 3. Horizon et stabilité

### Démarrage
- budget annuel des charges ;
- base annuelle correspondante de coûts rendus ;
- K de référence verrouillé pour éviter des prix erratiques.

### Commerce établi
- moyenne glissante, cible 12 mois ;
- recalcul contrôlé de K de référence ;
- simulation d'impact avant publication d'un nouveau catalogue.

### Pilotage courant
- calcul séparé de `K_observe` sur la période courante ;
- aucune modification automatique des prix ;
- alerte si l'écart dépasse un seuil configuré.

```text
EcartK = K_observe - K_ref
```

## 4. Données saisies par l'utilisateur

- achat, quantité, fournisseur, lot, facture et établissement ;
- frais directs et clé d'allocation ;
- charge d'exploitation, montant, période, justificatif et portée : établissement, plusieurs établissements ou entreprise ;
- règle de répartition d'une charge commune, uniquement si le mode automatique n'est pas retenu ;
- marge cible ou prix décidé.

L'utilisateur ne saisit pas K, la quote-part, CC2 ou les marges calculées.

## 5. Données calculées

- CD1 par ligne/variante/lot/établissement ;
- allocations des charges communes entre établissements ;
- CF retenues par établissement et période ;
- K de référence et K observé ;
- quote-part analytique par article ;
- CC2 estimé ;
- prix conseillé, marge commerciale et contribution économique estimée ;
- écart entre prix décidé, prix conseillé et objectif.

## 6. Affectation des charges

1. Affecter d'abord une charge à sa portée réelle : lot, sous-lot, établissement ou entreprise.
2. Une charge de lot/sous-lot augmente CD1; elle ne doit pas réapparaître dans CF.
3. Une charge d'établissement alimente CF de cet établissement.
4. Une charge entreprise est répartie entre établissements selon la clé retenue, puis intégrée à leur CF.
5. Les quotes-parts analytiques ne créent jamais de faux paiements.
6. La somme des quotes-parts doit se réconcilier avec le total CF à répartir, sous réserve d'un arrondi documenté.

## 7. Options avancées

- coût rendu (défaut recommandé) ;
- chiffre d'affaires ;
- unités, réservé aux produits homogènes ;
- pondération catégorie/rotation/encombrement ;
- pourcentages personnalisés.

Chaque changement de méthode est versionné, daté, expliqué et n'altère pas les périodes clôturées.

## 8. Affichage « Voir le calcul »

```text
Prix d'achat                         10 000 F
+ frais directs attribués             5 000 F
= coût rendu magasin (CD1)            15 000 F
x coefficient K de référence              20 %
= quote-part exploitation estimée      3 000 F
= coût complet estimé (CC2)           18 000 F
+ marge cible 30 %                     5 400 F
= prix conseillé                      23 400 F
Prix décidé par le propriétaire       25 000 F
```

L'écran indique la période, la méthode, la version de K, l'établissement et la date du dernier recalcul.

## 9. Garde-fous V1

- Ne jamais appeler CC2 « seuil exact de rentabilité ».
- Ne pas calculer automatiquement TVA, impôt, régime fiscal ou déclaration en V1.
- Ne pas inclure deux fois une même charge dans CD1 et CF.
- Ne pas modifier automatiquement un prix catalogue.
- Ne pas réécrire l'historique après un changement de méthode.
- Alerter lorsque la base de référence est absente, nulle, trop courte ou incohérente.

## 10. Critères d'acceptation

1. Un même jeu de données donne un résultat déterministe et explicable.
2. Les quotes-parts se réconcilient avec les charges retenues.
3. Le coût direct reste distinguable de l'allocation estimative.
4. Les résultats sont séparés par établissement.
5. Une simulation ne modifie aucune donnée publiée.
6. La publication d'un nouveau K crée une version avec date d'effet.
7. Les périodes clôturées restent reproductibles avec la méthode historique.
8. Le prix final peut différer du prix conseillé sans altérer le calcul.
