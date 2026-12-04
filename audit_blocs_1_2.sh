#!/usr/bin/env bash
set -eu
ROOT="android-client/app/src/main/java/cm/multicommerce/client"
fail=0
literal=$(grep -R -n 'Text("Choisir")' "$ROOT" --include='*.kt' | grep -v 'CatalogScreens.kt' | grep -v 'PurchaseWorkspaceComponents.kt' || true)
if [ -n "$literal" ]; then echo "Unexpected literal Choisir implementations:"; echo "$literal"; fail=1; fi
dup=$(grep -R -n 'style=MaterialTheme.typography.bodySmall).*selected' "$ROOT" --include='*.kt' || true)
# Required foundations
for token in 'Icons.Default.Search' 'JourneyActions' 'JourneyInfo' 'VisualVariantBuilder' 'Créer des variantes'; do
  grep -R -q "$token" "$ROOT" --include='*.kt' || { echo "Missing $token"; fail=1; }
done
# Product list search must not use catalogItemName anymore
if grep -q 'CatalogPolicy.searchKey(catalogItemName(item))' "$ROOT/CatalogScreens.kt"; then echo 'Product search still mixes variant attributes'; fail=1; fi
exit "$fail"
