# PROJECT MASTER · CP-CONST03
## Point de reprise actif
Date : 20 novembre 2026. Projet : plateforme Multi-Commerce, client Android natif.
Base reprise : paquet CP-CONST02. La construction continue ; aucune nouvelle validation métier n’est demandée au propriétaire.
**Statut exact : sources natives enrichies, contrôles statiques et banc Python/SQLite exécutés ; compilation Android non effectuée, aucun APK produit.**
L’absence de compilation ne prouve ni la compilabilité ni la non-compilabilité des sources. Ne pas confondre ces états.
Ce document est le point d’entrée actuel. Les anciens jalons sont historiques, pas des instructions concurrentes.

## Avancée de cette tranche
Le parcours local s’étend de la vente payée au comptant aux comptes clients :
1. Création d’un client identifié avec plafond de crédit.
2. Sélection d’un client dans le panier, ou maintien de la vente anonyme.
3. Vente identifiée intégralement payée, partiellement payée ou entièrement à crédit.
4. Refus du crédit anonyme, du dépassement de plafond et du crédit sans permission.
5. Relevé dérivé des écritures : montant, solde avant et solde après chaque écriture.
6. Consultation des factures restant à régler.
7. Règlement ultérieur distinct de la vente, avec caisse ouverte, permission et motif.
8. Reçu de règlement conservé et partageable en texte.
9. Facture originale figée ; situation actuelle calculée séparément.
10. Reprise du panier avec son client après fermeture de l’application.
Ces fonctions sont écrites dans les sources Kotlin/Compose/SQLite. Leur fonctionnement sur Android reste à vérifier.

## Invariants techniques de la tranche
- Une commande validée est atomique : écritures métier, caisse, compte, reçu, journal et résultat d’idempotence.
- Rejouer le même identifiant et la même charge ne crée pas un deuxième règlement.
- Réutiliser cet identifiant avec une autre charge est refusé.
- Un règlement ne crée pas une deuxième vente et ne touche pas au stock.
- Le solde n’est pas un champ éditable : il est calculé à partir des écritures.
- La facture d’origine ne change pas après règlement.
- Les reçus et liens de périmètre client sont protégés contre UPDATE/DELETE dans ce prototype.
- Le contexte client du brouillon est consommé dans la transaction de vente.
- Le nom de base existant est conservé ; migration additive du schéma Android v1 vers v2, sans effacement de secours.
- Le périmètre client est limité au magasin de l’acteur dans cette tranche locale. Ce n’est pas une redéfinition du futur référentiel entreprise/multi-magasins.
- Les empreintes des ventes anonymes CP-CONST02 restent compatibles : le champ client n’est ajouté à la charge que s’il existe.
- Une commande réussie suivie d’un échec d’actualisation n’est plus présentée comme une commande à répéter. Un bouton d’actualisation distinct est prévu.

## Preuves réellement obtenues
- 90 tests Python/SQLite réussis, dont 25 nouveaux scénarios comptes/règlements.
- 52 instructions SQL littérales du dépôt natif préparées par SQLite sur le schéma partagé.
- Initialisation des trois scripts SQL ligne par ligne réussie ; scripts Android et banc identiques.
- Ressources XML analysées et références aux dessins contrôlées.
- 24 tests instrumentés Android fournis, dont 14 nouveaux ; non exécutés.
- 5 tests unitaires Kotlin fournis ; non exécutés.
- HTML Opaline CP-OP11 inchangé, SHA-256 : ff953c4be409074068d2eac5b52f0100ecbfc23feb86d6ef93f8b8761e44820a.
- Contrôle de prérequis Android exécuté : Gradle exécutable absent, JAR du wrapper non fourni, plateforme SDK Android 36 absente. La compilation n’a donc pas démarré.
Les tests Python sont un banc de risques indépendant. Ils n’exécutent ni le Kotlin, ni Compose, ni le SQLite Android.
La préparation SQL ne vérifie pas les types Kotlin, les API Compose ou la résolution Gradle.

## Limites actuelles à ne pas masquer
- Pas d’APK, pas d’installation, pas de test sur téléphone ou tablette, pas de validation visuelle native.
- Le client reste un laboratoire local : identité/permissions de test, pas une authentification de production.
- La référence Opaline est conservée ; le portage visuel natif complet n’est pas déclaré terminé.
- Pas de synchronisation réelle multi-appareils, pas de chiffrement de production ni de licence signée opérationnelle dans cette tranche.
- Pas de passerelle de paiement : CASH, MOBILE_MONEY et CARD sont des moyens enregistrés localement, pas des paiements opérateur exécutés.
- Reçus et factures commerciaux non fiscaux ; la fiscalité reste hors périmètre.
- Pas encore d’interface complète pour modification des plafonds, annulations, avoirs, retours, avances ou ventilation d’un règlement sur plusieurs factures.
- Le relevé part de zéro : reprise d’anciens soldes/import comptable non implémentés.
- Listes et relevés locaux non paginés à ce stade ; optimisation nécessaire avant volumétrie réelle.
- L’alerte de rafraîchissement est une protection d’interface, pas une preuve de reprise robuste après arrêt brutal à chaque instant.

## Fichiers utiles et leur rôle
| Élément | Rôle |
|---|---|
| android-client/ | Sources Android natives cumulatives, ressources, configuration et tests à compiler. |
| risk-prototype/ | Banc Python/SQLite exécutable pour éprouver les invariants, distinct du client Android. |
| validate_sources.py | Contrôles SQL/XML/ressources, intégrité de la référence visuelle et exécution du banc. |
| VALIDATION_CP-CONST03.json | Résultats effectivement obtenus, avec compilation et tests natifs explicitement à faux. |
| tests-python-sqlite.log | Détail des 90 tests exécutés. |
| build_gate.py | Vérification des prérequis et lancement de la construction Android si disponibles. |
| BUILD_STATUS_CP-CONST03.json | État réel de la chaîne Android ; ici blocage avant compilation. |
| GUIDE_REPRISE_CP-CONST03.md | Parcours de recette et critères pour passer à un jalon Android validé. |
| design/ | Référence Opaline gelée et éléments hérités. |
| history/ et continuity/ | Jalons antérieurs conservés pour traçabilité, non prioritaires sur ce maître. |

## Suite de construction recommandée
Priorité : obtenir la première preuve native avant d’étendre encore les fonctions.
1. Rendre la chaîne Gradle/JDK/SDK reproductible, compléter le wrapper officiel et résoudre les éventuelles erreurs de compilation.
2. Produire un APK de test et les rapports des tests unitaires Kotlin.
3. Exécuter les 24 tests instrumentés, notamment migration, idempotence et annulation transactionnelle.
4. Recetter le parcours réel : réception → caisse → client → vente partielle → règlement → relevé → clôture.
5. Contrôler ensuite le portage Opaline sur téléphone et tablette, sans changer les choix verrouillés.
Ne pas annoncer ces cinq étapes comme effectuées dans CP-CONST03.

## Règles de continuité
Consulter ce maître avant de reprendre. Ne pas rouvrir les décisions validées sans conflit concret.
Distinguer systématiquement : décision validée, code écrit, test exécuté, compilation réussie et recette terrain.
Mettre à jour le maître après une brique importante ou une correction structurante.
Les paragraphes ci-dessous sont repris du maître précédent pour préserver les décisions produit et visuelles ; les états techniques actifs sont ceux exposés ci-dessus.

## Instruction propriétaire enregistrée
« Je valide cette charte graphique pour l’application donc le verrouiller. [...] Le contenu du fichier HTML de départ reste ta boussole [...] Poursuis la construction de l’application. Charte graphique verrouillée. »

## Référence visuelle définitive à cette étape
Opaline CP-OP11. Six apparences Forêt, Lagon, Argile, Prune, Champagne, Graphite, chacune clair/sombre. Icônes remplies colorées, liserés thématiques, raccourcis circulaires visibles sans défiler sur smartphone. Tablette : rail gauche pleine hauteur compact, libellés sous les icônes, espacement modéré. Aucun nouveau voile gauche. Ne rien redessiner sans demande explicite.
SHA-256 du HTML conservé : ff953c4be409074068d2eac5b52f0100ecbfc23feb86d6ef93f8b8761e44820a.

## Boussole fonctionnelle
Baseline v6.2 et registre actif prioritaires. Sources de continuité relues : PROJECT_MASTER_CONTINUITE_CP-D1-05.md, MATRICE_DECISIONS_CP-A01.md, AUDIT_REPRISE_CP-A01.md. Les 69 identifiants sont repris dans une matrice de suivi, sans prétendre que leurs fonctionnalités sont toutes implémentées. CAT-001 prévaut : Catégorie → Produit → Variante → unité sérialisée facultative ; modèle non obligatoire.

## Décisions préservées
Cinq métiers V1 ; Client + Administrateur distincts ; cible Android native Kotlin/Compose ; facture interne pour chaque vente même anonyme ; mouvements immuables pour stock et comptes ; lot central et quantité native conservée ; À statuer avant perte confirmée ; rôles/permissions distincts des licences ; pas de fiscalisation automatique V1 ; synchronisation et choix cryptographiques finaux toujours ouverts.

## Design : ce qui reste verrouillé
La référence `design/Opaline_6_Apparences_CP-OP11.html` est conservée à l’identique, empreinte SHA-256 vérifiée.
Les écrans natifs sont un **banc technique de raccordement**, pas une nouvelle proposition graphique et pas une reproduction visuelle validée. La navigation circulaire, le rail tablette, les proportions, animations, typographies, couleurs des icônes par apparence et la fidélité écran par écran restent à porter et à recetter. Ne pas considérer les onglets techniques comme un remplacement de la navigation approuvée.
