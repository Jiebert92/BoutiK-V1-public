# Regle de livraison imposee par le proprietaire

A partir du 21 novembre 2026 : aucune remise de bloc partiel, aucun suffixe de sous-livraison BLOC02A/B/C. Les checkpoints techniques peuvent rester internes, mais ne constituent pas des livrables utilisateur.

La prochaine remise autorisee est BLOC 2 complet, puis BLOC 3 complet, etc. Cette consigne ne vaut ni acceptation des checkpoints precedents, ni reduction du perimetre, ni autorisation de renommer un checkpoint incomplet en bloc termine.

## Conditions de cloture du bloc 2
- Architecture commerciale et gestion des etats achevees selon le cadrage.
- Organisation, utilisateurs, profils et droits effectivement raccordes et testes.
- Protection des donnees et recuperation du proprietaire implementees selon les exigences ; aucun contournement par reinitialisation destructive.
- Migration et conservation des donnees prouvees.
- Compilation Android, tests JVM et instrumentes, controles de qualite et recette des parcours reussis.
- Conformite graphique et ergonomique verifiee sur les formats et themes prevus.
- Projet cumulatif, APK de test, rapport et preuves disponibles.

## Blocage actuel
Gradle 9.1.0 n'est pas disponible dans l'environnement. Aucun outil de compilation distante n'a ete trouve parmi les capacites exposees. La recette Android n'est donc pas executable ici actuellement. Le bloc 2 comporte egalement encore du travail fonctionnel et architectural : ce n'est pas seulement un probleme de nommage ou de compilation.
Ne pas promettre une execution en arriere-plan ou une livraison future automatique.

## Instruction la plus récente : livraison sans validation Android locale
Le propriétaire autorise explicitement la poursuite et la livraison sans téléchargement de Gradle/SDK/compilateur dans cet environnement. La remise porte le nom Bloc 2, sans suffixe A/B/C. L’absence de compilation, d’APK et de recette native est indiquée dans le rapport ; elle ne doit pas être présentée comme une réussite. Cette autorisation ne supprime pas les exigences fonctionnelles ni les contrôles exécutables disponibles et ne vaut pas acceptation utilisateur.
