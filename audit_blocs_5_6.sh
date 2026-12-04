#!/usr/bin/env bash
set -eu
ROOT=android-client/app/src/main/java/cm/multicommerce/client
fail=0
require(){ grep -R -q "$1" "$ROOT" --include='*.kt' || { echo "Missing invariant: $1"; fail=1; }; }
# Shared selection/action grammar is actually consumed across modules
require 'CatalogChoice('
require 'SearchCreateChoice('
require 'JourneyInfo'
require 'JourneyActions'
require 'JourneyAdd'
# Core verticals / journeys remain present
for file in CommercialScreens.kt StockScreens.kt FloorPlanScreens.kt InvoiceScreens.kt AccessScreens.kt GovernanceScreens.kt DashboardScreens.kt PreparationScreens.kt SectorScreens.kt SupplyJourney.kt CatalogScreens.kt; do
  [ -s "$ROOT/$file" ] || { echo "Missing screen $file"; fail=1; }
done
# No third literal Choisir button implementation outside the two shared selectors.
unexpected=$(grep -R -n 'Text("Choisir")' "$ROOT" --include='*.kt' | grep -v 'CatalogScreens.kt' | grep -v 'PurchaseWorkspaceComponents.kt' || true)
[ -z "$unexpected" ] || { echo "$unexpected"; fail=1; }
# Product search must remain separated from variant display names.
! grep -q 'CatalogPolicy.searchKey(catalogItemName(item))' "$ROOT/CatalogScreens.kt" || { echo 'Product search regression'; fail=1; }
# One packaging/conversion engine.
require 'Relations de conversion'
require '@SALE_PACK'
! grep -q 'conversionLink' "$ROOT/VariantPackagingEditor.kt" || { echo 'Duplicate conversion switch'; fail=1; }
# Supplier / customer / stock / restaurant all expose common action primitives or shared choice.
grep -q 'JourneyActions' "$ROOT/CommercialScreens.kt" || fail=1
grep -q 'JourneyActions' "$ROOT/StockScreens.kt" || fail=1
grep -q 'AccessChoice' "$ROOT/AccessScreens.kt" || fail=1
grep -q 'FloorPlan' "$ROOT/FloorPlanScreens.kt" || fail=1
# No known wrong table spelling.
! grep -q 'INSERT INTO catalog_item(' "$ROOT/LocalCommerce.kt" || { echo 'catalog_item typo'; fail=1; }
exit "$fail"
