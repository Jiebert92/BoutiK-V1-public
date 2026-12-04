# PROJECT MASTER · CP-CONST04

## Point de reprise actif
CP-CONST04 succède à CP-CONST03. Il s'agit d'une tranche de consolidation des sources et de préparation de la preuve native, pas d'une application de production ni d'une livraison APK.

La référence Opaline validée et les décisions fonctionnelles restent inchangées. Ne pas rouvrir les métiers déjà traités. Ne pas présenter un test Python comme une preuve d'exécution Kotlin, Compose ou SQLite Android.

## Réalisé dans cette tranche
1. Quantités et montants : longueur d'entrée limitée avant conversion ; notation exponentielle refusée pour les quantités.
2. Brouillons : validation des lignes avant remplacement du brouillon précédent, sans réservation de stock.
3. Dix nouveaux tests JVM et six nouveaux tests Android écrits. Ces seize tests n'ont pas été exécutés ici.
4. Chaîne native automatisable ajoutée : build debug, compilation des tests Android, tests JVM, lint, puis tests instrumentés sur Android.
5. Rapports liés à l'empreinte SHA-256 des sources ; absence de preuve = BLOCKED, jamais PASS.
6. Workflow CI fourni mais non déclenché. Aucun dépôt distant créé, aucun code envoyé.

## Preuves réellement obtenues
- 90 tests Python du moteur de référence : réussis.
- 6 tests Python du contrôleur de preuves : réussis.
- Total : 96 tests Python exécutés, zéro échec.
- Syntaxe Python et ressources XML Android contrôlées.
- Précontrôle natif exécuté : BLOCKED, motif GRADLE_9_1_0_NOT_AVAILABLE, code de sortie 2.
- Aucun APK produit. Aucun test JVM/Kotlin ou instrumenté Android exécuté.
- Les fichiers visuels approuvés inclus dans le socle n'ont pas été modifiés ; liste de contrôle dans evidence/CP-CONST04/checks.json.

## Limites toujours ouvertes
- La compilation Android, le lint Android et la recette sur appareil restent non réalisés.
- Le lanceur gradlew hérité n'est pas un Gradle Wrapper complet : le JAR officiel n'est pas fourni. La chaîne de vérification utilise une installation explicite de Gradle 9.1.0.
- Le prototype local conserve les limites de sécurité et d'exploitation de CP-CONST03. Cette tranche ne revendique ni authentification de production, ni chiffrement de production, ni synchronisation distribuée achevée.
- Les tests instrumentés ajoutés vérifient la réouverture du dépôt SQLite, pas une recette complète de mort du processus ou de rotation de l'interface Compose.
- Aucune migration métier ou fiscale nouvelle, aucun élargissement de périmètre.

## Suite de construction recommandée
Priorité : obtenir une première exécution de la chaîne native sur un environnement Android équipé, corriger les erreurs réelles éventuelles, puis effectuer la recette smartphone/tablette. Ne pas empiler d'autres modules en qualifiant implicitement cette étape de terminée.

## Fichiers utiles et leur rôle
- android-client/ : sources Kotlin/Compose cumulatives.
- tools/native_gate.py : exécute les phases natives et conserve les preuves ; ne remplace pas Android.
- tools/test_native_gate.py : tests Python du contrôleur de preuves.
- .github/workflows/android-native.yml : automatisation proposée, non déclenchée.
- BUILD_NATIVE_CP-CONST04.md : prérequis, commandes, critères et limites.
- evidence/CP-CONST04/ : journaux des contrôles réellement exécutés.
- evidence/native/build.json : blocage natif réellement constaté.
- risk-prototype/ : moteur Python de référence et tests, distinct du client Android.
- history/ : anciens checkpoints et documents de remise, uniquement historiques.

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
