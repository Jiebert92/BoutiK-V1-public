# Baseline active v6.2 - Lire en premier

**Date :** 20 novembre 2026  
**Portée :** paquet opérationnel ne contenant que les décisions encore en vigueur.

## Ce qui a changé

- 69 décisions actuelles sont conservées.
- Les 6 options `ECARTEE` et les 2 formulations `REMPLACEE` ont été retirées du paquet actif.
- Les décisions `HORS_V1` restent présentes : elles définissent toujours les limites actuelles de la V1.
- Les sources historiques et le rapport de réconciliation ne sont pas inclus, afin d’éviter de réintroduire des formulations caduques dans le dossier de travail.

## À quoi sert chaque fichier

| Fichier | À quoi il sert | Contenu en quelques mots |
|---|---|---|
| `00_LIRE_EN_PREMIER.md` | Point d’entrée du paquet | Portée, ordre de lecture et rôle de chaque fichier. |
| `DECISIONS_ACTIVES_v6.2.md` | Référence humaine des décisions | 69 décisions actives, groupées par statut, avec provenance et notes. |
| `DECISIONS_ACTIVES_v6.2.csv` | Tri, filtre et revue dans un tableur | Le même registre, une décision par ligne. |
| `DECISIONS_ACTIVES_v6.2.json` | Intégration et automatisation | Le même registre en données structurées, avec total et portée. |
| `PROJECT_MASTER_v6.2_ACTIF.md` | Référence fonctionnelle principale | Vision produit, modules, règles métier, limites V1 et travaux encore ouverts. |
| `DOSSIER_TECHNIQUE_CADRAGE_v1.2.md` | Transformer la vision en conception technique | Architecture cible, données, navigation, sécurité, tests et livrables attendus. |
| `PROMPT_MAITRE_v2.2_ACTIF.md` | Piloter l’agent ou l’équipe de réalisation | Mission, ordre d’exécution, gates, qualité, phases et règles de livraison. |
| `SPEC_MOTEUR_COUTS_v1.1.md` | Spécifier et tester le moteur de coûts/prix | CD1, charges d’exploitation, coefficient K, lissage, coût complet estimé, prix conseillé et contrôles. |
| `ARBITRAGE_UX_REQUIS.md` | Lever le dernier gate visuel | Choix à faire entre direction complète, hybride précis ou nouvelle itération ciblée. |
| `MANIFEST.json` | Vérifier l’intégrité du paquet | Liste des fichiers, tailles et empreintes SHA-256. |

## Ordre de lecture recommandé

1. `DECISIONS_ACTIVES_v6.2.md`
2. `PROJECT_MASTER_v6.2_ACTIF.md`
3. `ARBITRAGE_UX_REQUIS.md`
4. `DOSSIER_TECHNIQUE_CADRAGE_v1.2.md`
5. `SPEC_MOTEUR_COUTS_v1.1.md`
6. `PROMPT_MAITRE_v2.2_ACTIF.md`

## Règle de priorité

`DECISIONS_ACTIVES_v6.2.md` > `PROJECT_MASTER_v6.2_ACTIF.md` > `DOSSIER_TECHNIQUE_CADRAGE_v1.2.md` > autres fichiers du paquet.
