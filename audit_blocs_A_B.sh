#!/usr/bin/env bash
set -eu
R=android-client/app/src/main/java/cm/multicommerce/client
for t in 'object DeletionPolicy' 'DeletionMode' 'DeletionRisk' 'DeletionConfirmDialog' 'fun deletedItems' 'CommerceQuery.DeletedItems' 'Éléments supprimés' 'fun deletionDecision' 'archiveCatalog'; do grep -R -q "$t" "$R" --include='*.kt' || { echo "missing $t"; exit 1; }; done
# destructive DELETE of catalog entities is forbidden in the new lifecycle engine
! grep -R -E 'DELETE FROM catalog_(families|items|packaging|categories)' "$R" --include='*.kt' | grep -v 'test' >/dev/null || { echo 'physical catalog delete found'; exit 1; }
# Existing catalog actions must preserve history
 grep -q 'CATALOG_ARCHIVE_CHANGED' "$R/LocalCommerce.kt"
echo 'A_B_AUDIT_OK'
