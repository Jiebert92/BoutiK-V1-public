# Correctif smartphone des blocs tablette 1 et 2, base cumulative 0.9.4-T56

Le mode tablette est désormais conditionné par smallestScreenWidthDp >= 600, en plus des dimensions disponibles. Le menu mobile, l’accueil compact et la présentation compacte des parcours sont conservés en dessous de ce seuil. Les seuils de navigation tablette restent inchangés. Aucun changement de données, permissions ou logique métier.

Contrôle JVM : six configurations de fenêtre validées dont téléphone paysage, seuil 599/600 et tablette en fenêtre étroite. APK et rendu non validés.

Ouvrir android-client dans Android Studio et compiler :app:assembleDebug. Sur téléphone, tourner l’appareil et vérifier le menu et l’accueil. Sur tablette, vérifier le menu latéral, les panneaux et le repli en écran partagé. Pendant une saisie, tourner l’appareil et vérifier le contenu du formulaire, le clavier et l’action principale.
