# BoutiK | Audit tablette et préparation

Base : BoutiK B56 après le correctif des 25 tests. Audit des sources, pas une observation sur tablette. Trois modifications immédiates livrées. La refonte tablette n’a pas été codée dans cette passe.

## État actuel

- Le shell propose un rail gauche de 96 dp à partir de 600 dp. Plusieurs compositions prennent la largeur de la fenêtre entière pour référence; le rail et les marges réduisent pourtant l’espace utile. Au bord des seuils, il faut mesurer le contenu après navigation et marges avant de décider du nombre de colonnes.
- `ViewportPolicy` applique déjà largeur, hauteur et taille de police à certaines vues à deux panneaux. Accueil, réglages, assistants et dialogues n’ont pas tous la même règle. `JourneyFrame` utilise `screenWidthDp`; `OpalineDialog` limite la plupart des dialogues à 490 dp, 880 dp seulement pour les dialogues explicitement larges.
- La vente et certaines vues liste-détail disposent déjà de deux panneaux; le panier visible et le plan de salle sont de bonnes bases. Les variantes restent dans un dialogue avec des tuiles dont la hauteur dépend du contenu. Égaliser par groupe sans forcer une hauteur fixe qui couperait les textes agrandis.
- La conservation du contexte au changement de dimensions est une exigence de recette (étape, variantes, quantités, panier et pièce jointe). La revue seule ne prouve pas une perte ni une conservation à la rotation.

## Livré dans cette passe

- Lagon est l’apparence de repli quand aucun choix n’est enregistré. Pas de réinitialisation d’une préférence existante.
- Sur appareil compatible, l’écran de connexion indique le chemin d’activation; après connexion, l’accueil présente « Activer l’empreinte » si le compte a un PIN et si l’option n’est pas encore activée. Réutilisation du dialogue de confirmation du PIN et de l’invite système existants; aucun enrôlement automatique, pas de changement du circuit de sécurité.
- Accueil boutique : Vendre, Achats (commande et réception), Caisse, Stock. Rapports reste au menu. Les accès rapides filtrent selon les droits et le mode de la boutique. Cercles de même diamètre, espaces réguliers; repli à deux colonnes lorsque le contenu est étroit ou la police grande. Le bouton inclut le libellé et l’icône.
- 27 contrôles ciblés passés, dont analyse Kotlin de l’ensemble des sources, intégrité métier et contrat des raccourcis. Le journal de 712 réussites concerne la base B56 avant ces changements. Aucune compilation ou recette sur appareil de ces nouvelles modifications validée.

## Six gros blocs de développement tablette

1. Coque et dimensions utiles : une politique unique basée sur la largeur et la hauteur du contenu, la police et le clavier; rail gauche compact en portrait et extensible avec libellés en paysage lorsque la place le permet. Gestion du magasin et de Réglages sans déplacer les destinations. Conserver sélection, focus et brouillons lors du redimensionnement.
2. Système de tuiles, accueil et pilotage : grilles stables, mêmes hauteurs dans chaque groupe, intervalles réguliers et texte lisible sans coupure. Portrait : priorité puis indicateurs. Paysage : indicateurs et alertes/actions visibles simultanément; ne pas agrandir les cartes à vide.
3. Catalogue et variantes : portrait, sections larges et récapitulatif accessible sans quitter la saisie; paysage, valeurs visuelles d’un côté et combinaisons réelles de l’autre. Réutiliser couleurs, tailles, matières, prix, conversions et référentiels; ne jamais générer de produit cartésien.
4. Approvisionnement et stock : portrait, fiche principale avec aperçu repliable; paysage, liste et détail simultanés (lot/commande/réception, stock/transfert/inventaire). Un panneau de travail remplace les cascades de dialogues de saisie; seules les confirmations courtes restent modales.
5. Vente, caisse et service : portrait, panier résumé toujours accessible, dépliable; paysage, catalogue/panier côte à côte, bouton Encaisser et total visibles; écran partagé plan de salle et commande si la hauteur le permet. Conserver la vente en cours et les permissions à la rotation.
6. Réglages, documents, accessibilité et qualification : navigation stable des paramètres, liste-détail des clients et factures lorsque possible, revue des écrans secondaires. Tester portrait/paysage, écran partagé, clavier, grandes polices, lecteur d’écran, rôles. Capturer sur appareil, compiler et valider avant revendication de diffusion.

Critère transversal : une rotation ne remet ni la commande, ni les variantes, ni le panier à zéro. Peu importe l’orientation, les commandes principales restent visibles et les outils de paiement et de stock conservent le même comportement métier.
