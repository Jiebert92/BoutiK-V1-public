from source_resources import source_with_strings
from pathlib import Path
import unittest,sqlite3,re
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
A=ROOT/'android-client/app/src/main/assets'
class JourneyDeliveryTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:')
  self.db.executescript((A/'international_schema.sql').read_text())
 def tearDown(self):self.db.close()
 def test_migration_is_repeatable(self):self.db.executescript((A/'international_schema.sql').read_text())
 def test_party_scope_is_independent(self):
  self.db.execute("INSERT INTO party_international VALUES('s','CUSTOMER','c','Canada','CAD')")
  self.db.execute("INSERT INTO party_international VALUES('s','SUPPLIER','c','Chine','USD')")
  self.assertEqual(2,self.db.execute('SELECT COUNT(*) FROM party_international').fetchone()[0])
 def test_fx_snapshot_is_immutable(self):
  self.db.execute("INSERT INTO purchase_fx VALUES('p','s','USD','XAF','10.25','600','2026-11-20','manual','2026-11-20','op')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE purchase_fx SET rate='700'")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('DELETE FROM purchase_fx')
 def test_fx_snapshot_rolls_back(self):
  with self.assertRaises(RuntimeError):
   with self.db:
    self.db.execute("INSERT INTO purchase_fx VALUES('p','s','USD','XAF','10','600','2026-11-20','manual','2026-11-20','op')")
    raise RuntimeError('abort')
  self.assertEqual(0,self.db.execute('SELECT COUNT(*) FROM purchase_fx').fetchone()[0])
 def test_both_entry_points_are_wired(self):
  s=source_with_strings(K/'CatalogScreens.kt')
  for token in ['SupplyJourneyState(true)','SupplyJourneyState(false)','SupplyJourney(commerce,draft,view,sector']:self.assertIn(token,s)
 def test_drafts_clear_with_session(self):self.assertIn('directJourney=null;orderJourney=null;supplyKind=null',source_with_strings(K/'CatalogScreens.kt'))
 def test_settings_panel_is_invoked(self):self.assertIn('FxSettingsPanel(storeId,canManageFx)',source_with_strings(K/'OpalineSettings.kt'))
 def test_customer_creation_at_checkout_is_international(self):
  s=source_with_strings(K/'MainActivity.kt');self.assertIn('InternationalCustomerDialog',s);self.assertIn('repository.addInternationalCustomer',s)
 def test_supplier_country_is_not_shop_default(self):
  s=source_with_strings(K/'CommercialScreens.kt');self.assertIn('InternationalFields(country,currency,phone',s)
 def test_transaction_contains_permissions_and_snapshots(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun saveSupplyJourney(',1)[1].split('@Synchronized fun addCustomer(',1)[0]
  for token in ['command("buy.write"','auth("receive.validate")','auth("supplier.accounts")','auth("cost.write")','INSERT INTO purchase_fx','INSERT INTO purchase_order_lines','INSERT INTO cost_direct_shares']:self.assertIn(token,s)
 def test_phone_and_tablet_layouts(self):
  s=source_with_strings(K/'JourneyFrame.kt')
  for token in ['ViewportPolicy.twoPanels(maxWidth.value.toDouble()','safeDrawingPadding()','imePadding()','Modifier.weight(1f).fillMaxHeight()','Votre récapitulatif']:self.assertIn(token,s)
 def test_presets_are_dimension_specific(self):
  s=source_with_strings(K/'CatalogPresets.kt');self.assertIn('baseUnit=="kg"',s);self.assertIn('baseUnit=="litre"',s);self.assertNotIn('PackagingPreset("Palette",1,1',s)
if __name__=='__main__':unittest.main()
