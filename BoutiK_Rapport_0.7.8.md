# BoutiK 0.7.8 | Charges dans les rapports d’activité

Sources cumulatives de la 0.7.7 (code Android 88). Livraison pour recette, sans APK. La refonte globale n’est pas déclarée terminée.

## Livré
- Le texte partagé, le PDF et le CSV incluent le montant des charges réelles déjà visible à l’écran. Les quatre présentations utilisent le même rapport chargé. Le CSV conserve la valeur numérique de la charge dans une colonne distincte.
- Seules les charges déjà retenues par le calcul existant et dont la période est entièrement comprise sont affichées. Si le rapport indique des charges qui chevauchent la période, une mention précise qu’elles sont exclues. Aucune ventilation au prorata n’est introduite. Un montant nul est affiché comme tel; une valeur absente ne crée pas un faux zéro.
- Les libellés distinguent les charges du résultat net. Les règles de vente, de créance, la navigation et la portée des permissions n’ont pas changé.

## Contrôles
12 contrôles locaux réussis : 10 régressions de consultation et 2 vérifications statiques de la transmission des charges et de l’avertissement. L’archive est vérifiée et identique au ZIP intégré au HTML. La compilation Android s’arrête au téléchargement de Gradle (`UnknownHostException: services.gradle.org`). Aucun APK, aucun rendu Android vérifié.

## Recette prioritaire
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Dans une boutique de test, choisir une période contenant entièrement une charge mais chevauchant seulement une deuxième. Comparer écran, texte, PDF et CSV : le montant doit être identique et l’avertissement doit apparaître dans les quatre. Élargir la période pour inclure complètement la deuxième charge, puis vérifier la disparition de l’avertissement s’il ne reste aucune autre charge partielle. Refaire avec une période sans charge.
