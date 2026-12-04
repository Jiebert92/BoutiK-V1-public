#!/usr/bin/env bash
set -eu
ROOT=android-client/app/src/main/java/cm/multicommerce/client
fail=0
for token in 'J’achète en' 'Je vends en' 'Relations de conversion' 'packagingSetups' 'salePackagingIds' 'setSalePackaging' 'Type de charge *' 'saveLotCommonCharge' 'createPurchaseOrder' 'receive'; do
  grep -R -q "$token" "$ROOT" --include='*.kt' || { echo "Missing: $token"; fail=1; }
done
if grep -R -q 'conversionLink' "$ROOT/VariantPackagingEditor.kt"; then echo 'Old conversion switch remains'; fail=1; fi
if grep -q 'INSERT INTO catalog_item(' "$ROOT/LocalCommerce.kt"; then echo 'Invalid catalog_item table remains'; fail=1; fi
exit "$fail"
