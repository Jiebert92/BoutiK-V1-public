# Opaline · Livraison source du Bloc 4

**Version : 0.0.21-BLOC04**  
**Base commerciale : version 5**  
**Date : 21 novembre 2026**

## Statut et portée

Le moteur de coûts, sa persistance, les autorisations et les parcours communs sont raccordés au projet cumulatif. Le schéma n’est plus seulement préparatoire : il est activé dans la création et les migrations de CommerceDb.

Cette remise clôt l’intégration source du périmètre analytique décrit ci-dessous. Elle ne constitue pas une qualification Android ou une acceptation utilisateur. **Aucune compilation Android, aucun APK, aucune exécution des tests instrumentés et aucune recette visuelle sur appareil ne sont annoncés comme réussis.** La réserve native des blocs précédents reste ouverte, conformément à l’autorisation de poursuivre sans télécharger un environnement Android ici.

## 1. Frais directs et coût rendu magasin

- Dépenses identifiées par une référence unique dans le magasin, avec libellé, montant, période, référence de justificatif et motif.
- Classification exclusive frais direct / exploitation. Une même référence normalisée ne peut pas être saisie dans les deux classes du même magasin. Cette protection ne remplace pas le contrôle humain de deux références différentes désignant la même facture.
- Affectation à une seule ligne ou répartition par valeur d’achat, quantité, poids, volume, cartons ou pondération personnalisée.
- La valeur d’achat est proposée comme méthode de départ. Pour valeur et quantité, les bases sont relues depuis les lignes d’achat, pas prises dans un résultat saisi arbitrairement.
- Les quantités doivent avoir une unité comparable. Les poids/volumes/cartons sont des bases déclarées dans une unité commune, sous la responsabilité de l’utilisateur autorisé.
- Répartition au plus fort reste avec départage stable par identifiant : les francs attribués totalisent exactement la dépense. Les fractions sources restent conservées.
- CD1 = achat net connu + frais directs attribués. Un prix d’achat inconnu n’est jamais remplacé par zéro.
- Coût unitaire sur quantité acceptée, commandée ou manuellement justifiée. La quantité commandée est explicitement prévisionnelle. Les remboursements, avoirs, pertes et rendements ne sont pas inventés : le montant net ou la quantité retenue peuvent être corrigés explicitement avec motif.
- Chaque publication crée une version immuable avec ses entrées. Un frais tardif ou annulé ne réécrit pas les anciennes versions : il faut publier une nouvelle version CD1 pour les prochains calculs.

## 2. Charges d’exploitation et charges communes

- Charges réelles et prévisions budgétaires séparées. Un budget ne s’additionne pas aux charges réelles dans le même K.
- Période, montant, justificatif de référence et motif conservés.
- Charges communes réparties entre établissements selon des poids explicitement justifiés : coûts rendus, chiffre d’affaires, surface ou autre clé cohérente.
- Le droit dédié est contrôlé pour chaque établissement destinataire et la société doit être la même. La session ne change pas de magasin et l’autorisation ordinaire reste strictement liée à son magasin.
- La dépense globale est conservée à l’origine, mais seules ses quotes-parts alimentent les charges locales. Le total global n’est pas compté une deuxième fois dans les CF de l’origine.
- Aucune répartition analytique ne crée un paiement, un encaissement ou un mouvement de stock.
- Annulation traçable pour les calculs futurs, sans effacement de la source. Une charge commune s’annule depuis son origine, avec contrôle des droits et des périodes de tous les destinataires.

## 3. K de référence, K observé et coût complet estimé

Formules appliquées :

- K de référence = CF retenues / base CD1 du même magasin et du même horizon.
- Quote-part d’exploitation estimée = CD1 unitaire × K de référence.
- CC2 estimé = CD1 unitaire + quote-part estimée.

L’utilisateur saisit les charges et la base CD1, pas K ni CC2. La base est déclarée et justifiée : budget annuel de démarrage ou total CD1 rapproché du même horizon. Elle n’est pas présentée comme une extraction automatique d’un grand livre comptable.

Parcours : simulation, consultation de K et de son impact sur les coûts connus, puis publication explicite d’une nouvelle version avec date d’effet et motif. Une modification des entrées entre simulation et publication est détectée. La publication d’un K ne change aucun prix catalogue.

Deux méthodes sont distinguées : budget annuel applicable dans son horizon et historique glissant applicable après la période observée. La cible est douze mois ; un horizon plus court déclenche un avertissement. Une base nulle est refusée. Une absence de charges connues n’est pas transformée silencieusement en K nul : une charge explicitement nulle peut établir ce cas.

Une charge qui chevauche partiellement l’horizon n’est pas omise en silence. Il faut choisir un horizon cohérent ou ventiler explicitement la charge. Le bloc ne prorate pas automatiquement les loyers et budgets annuels sur des mois.

K observé est calculé séparément, avec un seuil d’alerte en points de pourcentage. Il ne remplace pas K de référence et ne change aucun prix.

## 4. Simulation et décision de prix

- Majoration du coût complet estimé en pourcentage ou ajout d’une marge fixe.
- Arrondi commercial séparé du calcul source, au-dessus ou au plus proche selon le pas choisi.
- Prix conseillé et prix décidé conservés séparément.
- « Voir le calcul » : CD1, quote-part estimée, CC2 estimé, prix avant arrondi, prix conseillé, marge brute, contribution estimée, version de référence et horizon.
- La majoration de 30 % du coût n’est pas appelée taux de marge de 30 % du chiffre d’affaires.
- Une simulation n’écrit pas dans le catalogue. L’application du prix décidé exige une action explicite, un motif et les droits de publication et de modification du catalogue.
- Le prix s’applique aujourd’hui à cet article du magasin courant. Il ne s’agit pas d’un moteur de programmation de prix futurs. Les factures et décisions passées restent inchangées.

Exemple de contrôle normatif, utilisé uniquement dans les tests : achat 10 000 F + frais 5 000 F = CD1 15 000 F ; K 20 % ; quote-part estimée 3 000 F ; CC2 estimé 18 000 F ; majoration 30 % ; prix conseillé 23 400 F ; prix propriétaire indépendant à 25 000 F. Ces données de test ne sont pas injectées dans le commerce.

## 5. Valorisation analytique et périodes closes

- Simulation sur les couches actuellement présentes, à partir de leurs dernières versions CD1 connues.
- CMP proposé par défaut, FIFO ou identification d’une couche spécifique.
- Refus si une couche concernée n’a pas de coût connu, si le stock est insuffisant ou si la portée magasin/article ne correspond pas.
- La valorisation peut être conservée avec les couches et le résultat exacts, sans consommer le stock.
- Les périodes analytiques terminées peuvent être closes avec référence K, méthode, état capturé et empreinte SHA-256. L’instantané est immuable et ne contient pas récursivement les anciens instantanés de clôture.
- Les sources d’une période close et les publications de références rétroactives sont protégées.

**Frontière importante :** il s’agit de valorisations analytiques de quantités actuellement présentes et d’instantanés conservés. Le bloc ne comptabilise pas automatiquement un coût des marchandises vendues à chaque vente, ne reconstruit pas un stock historique de fin de mois et ne recalcule pas les marges des anciennes factures. Le choix FIFO de la simulation ne change pas la politique de sortie physique du module de vente. L’identification spécifique porte ici sur une couche d’approvisionnement, pas encore sur un numéro de série d’appareil. Ces fonctions ne sont pas annoncées comme livrées.

## 6. Architecture et sécurité

- Migration additive des bases commerciales 1, 2, 3 et 4 vers 5, sans suppression des données antérieures.
- Tables de sources, allocations, parts, coûts rendus, références K, décisions de prix, valorisations et clôtures.
- Transactions, idempotence, contrôle de session et audit réutilisés pour les mutations.
- Quatre droits dédiés : consultation, saisie/répartition, publication, répartition interétablissements.
- Le propriétaire dispose de ces droits par défaut ; vendeur, employé et gérant n’en reçoivent pas automatiquement. Les profils personnalisés restent configurables.
- L’autorisation interétablissements est limitée à la répartition des charges de la même société. L’autorisation ordinaire n’a pas été élargie.
- Formulaires et simulations rattachés au ViewModel de session, entrées copiées avant passage au travailleur, purge au verrouillage et à la fermeture de session.
- Les rapports commerciaux existants restent accessibles à côté des coûts. Les composants graphiques communs de la charte verrouillée sont réutilisés.

## 7. Vérifications réellement exécutées

**235 tests d’outillage distincts réussis, sans échec ni test ignoré dans les groupes terminés.**

- Suite complète de 234 tests réussie, puis 16 contrôles ciblés après l’ajout final de l’autorisation interétablissements. Quinze sont déjà dans la suite ; un seul est nouveau, d’où 235 tests distincts et non 250.
- Le test du moteur Java compile et exécute le code de production sur JVM : 52 scénarios, dont un scénario de propriétés sur 2 000 jeux de répartition reproductibles. Ces scénarios ne sont pas ajoutés une deuxième fois au total d’outillage.
- Contraintes SQLite et schéma actif, raccordement des sources et préparation des requêtes SQL.
- Migrations SQLCipher sous Linux 1 → 5, 2 → 5, 3 → 5 et 4 → 5, intégrité, clés étrangères et conservation des lignes d’origine.
- Analyse grammaticale des sources Kotlin et contrôle des paramètres SQL. Une analyse grammaticale n’est pas une compilation Kotlin.
- Les commandes commerciales historiques protégées par empreintes restent inchangées par ce bloc. Le formulaire progressif partagé a été ajusté pour conserver la transition vers le formulaire suivant sans effacer celui-ci.

**25 nouveaux tests instrumentés de dépôt sont fournis, non exécutés ici.** Le projet en contient 153 au total. Ils ne sont pas comptés parmi les 235 tests exécutés.

Journaux : `evidence/BLOC04/all-tests.log`, `cost-tests.log`, `final-scope-tests.log` et `validation-summary.json`.

## 8. Réserves de validation et limites

- Pas de compilation Android, d’APK ni de recette native validés pour cette révision.
- Rotation réelle, clavier, accessibilité, grands volumes et comparaison visuelle sur smartphone/tablette restent à vérifier.
- Les listes sont paginées à l’écran ; les données du magasin sont encore chargées ensemble sur le travailleur. Les très gros volumes ne sont pas qualifiés.
- La saisie de bases et pondérations reste explicite. Le système ne certifie pas qu’un poids saisi correspond à une pesée ou qu’une base déclarée provient d’une comptabilité complète.
- Pas de calcul automatique de TVA, impôt, régime fiscal ou déclaration.
- Les justificatifs sont des références textuelles, pas une gestion de pièces jointes numérisées.
- Pas de paiements fournisseurs, de synchronisation distante ou de sauvegarde/restauration opérationnelle ajoutés par ce bloc.
- Les limites de valorisation historique sont détaillées à la section 5, et ne doivent pas être confondues avec une comptabilité de stock complète.

## 9. Fichiers et utilisation

Le ZIP est cumulatif : ouvrir `Opaline_Bloc_4/android-client` dans l’environnement Android prévu. Commencer par `LIRE_EN_PREMIER.md`, puis lire `RECETTE_BLOC_4.md`. Aucun SDK, compilateur Kotlin ni distribution Gradle n’a été téléchargé ici.

- `android-client/` : sources, schémas actifs et tests.
- `evidence/BLOC04/` : résultats et limites des contrôles.
- `PROJECT_MASTER_BLOC_4.md` : point de contrôle actif et continuité.
- `RECETTE_BLOC_4.md` : scénarios à exécuter sur l’application compilée.
- `MANIFEST_SHA256_BLOC_4.txt` : empreintes de cette remise.

L’enveloppe HTML contient le même ZIP et le rapport. Ce n’est ni une maquette interactive de l’application ni un APK.
