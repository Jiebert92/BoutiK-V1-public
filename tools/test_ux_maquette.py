from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
def text(n): return (K/n).read_text(encoding='utf-8')
def test_shell_unchanged_from_v060_marker():
 assert 'No permanent navigation bar on phone' in text('OpalineComponents.kt')
 assert 'header-lock' in text('OpalineComponents.kt') and 'global-search' in text('OpalineComponents.kt') and 'header-alerts' in text('OpalineComponents.kt')
def test_storyboard_steps_and_visual_labels():
 s=text('SupplyJourney.kt')
 for v in ['Lot + fournisseur','Article + variantes + conditionnements','Prix + justificatif','J’achète en','Je vends en','Coût d’acquisition','Justificatif']:
  assert v in s
def test_lot_reference_is_reserved_without_empty_lot():
 s=text('LocalCommerce.kt').split('fun reserveDraftLot',1)[1].split('fun draftLotReference',1)[0]
 assert 'assignReference("LOT"' in s and 'INSERT INTO lots' not in s
def test_change_log_and_owner_reference_removal_are_audited():
 s=text('LocalCommerce.kt')
 assert 'fun changeLog' in s and 'OWNER_REQUIRED' in s
 assert 'fun ownerRemoveReferenceChoice' in s and 'REFERENCE_REMOVED' in s
def test_variant_visual_swatch_and_overflow():
 s=text('VariantVisualBuilder.kt'); assert 'visualSwatch(' in s and 'verticalScroll(' in s and 'Ajouter la variante' in s
