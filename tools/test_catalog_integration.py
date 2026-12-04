from pathlib import Path
import unittest,re,sqlite3
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
A=ROOT/'android-client/app/src/main/assets'
class CatalogIntegrationTests(unittest.TestCase):
 def test_schema_version_twenty_and_explicit_upgrade(self):
  s=(K/'LocalCommerce.kt').read_text();self.assertIn('EncryptedOpenHelper(ctx,name,25)',s);self.assertIn('oldVersion in 1..24 && newVersion==25',s)
  self.assertIn('add("catalog_schema.sql");add("catalog_backfill.sql")',s)
 def test_every_literal_repository_sql_prepares(self):
  db=sqlite3.connect(':memory:')
  try:
   for name in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql','catalog_schema.sql','cost_schema.sql','stock_schema.sql','commercial_schema.sql','sector_schema.sql','alert_schema.sql','floor_schema.sql','mode_schema.sql','order_schema.sql','photo_schema.sql','reference_schema.sql','units_schema.sql','category_thumb_schema.sql','international_schema.sql','floor_zones_schema.sql','floor_service_schema.sql','preparation_schema.sql','integrity_b12_schema.sql','governance_b34_schema.sql','transversal_v23_schema.sql','capital_v24_schema.sql','sale_cost_v25_schema.sql']:db.executescript((A/name).read_text())
   queries=re.findall(r'(?:rows|one|write|scalar|array)\("([^"\n]+)"',(K/'LocalCommerce.kt').read_text())
   tested=0
   for sql in queries:
    if '$' in sql:continue
    db.execute('EXPLAIN '+sql,[None]*sql.count('?'));tested+=1
   self.assertGreaterEqual(tested,115)
  finally:db.close()
 def test_all_new_mutations_use_transactional_permission_wrapper(self):
  from command_integrity import commands
  methods=commands((K/'LocalCommerce.kt').read_text())
  for name in ['saveCategory','createFamily','editFamily','setVariantPrice','saveAlias','savePackaging','saveSupplier','archiveCatalog','editPurchaseLot','linkLegacySupply','createPurchase','createVariantPurchase']:
   self.assertIn('return command(',methods[name],name)
 def test_variant_first_purchase_is_one_transaction(self):
  s=(K/'LocalCommerce.kt').read_text().split('@Synchronized fun createVariantPurchase(',1)[1].split('@Synchronized fun addProduct(',1)[0]
  self.assertIn('auth("catalog.write")',s);self.assertIn('insertVariant(op,at,',s);self.assertIn('purchaseRows(op,at,',s)
  self.assertNotIn('@Synchronized fun createVariant(', (K/'LocalCommerce.kt').read_text())
 def test_direct_receipt_checks_extra_permission_and_shared_path(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun purchaseRows(',1)[1].split('@Synchronized fun createVariantPurchase(',1)[0]
  self.assertIn('auth("receive.validate")',s);self.assertIn('recordReceipt(op,at,',s)
 def test_estimate_never_accepted_as_exact_stock(self):
  self.assertIn('val ordered=converted.stockQuantityMilli()',(K/'LocalCommerce.kt').read_text())
 def test_source_has_no_unprotected_new_repository(self):
  s=(K/'CatalogScreens.kt').read_text();self.assertNotIn('LocalCommerce(',s);self.assertIn('commerce.execute(work)',s);self.assertIn('commerce.read(CommerceQuery.Catalog',s)
 def test_state_is_session_owned_and_cleared(self):
  s=(K/'CommerceWorkspaceState.kt').read_text();self.assertIn('val catalog=CatalogWorkspace()',s);self.assertIn('catalog.clear()',s)
  s=(K/'CatalogScreens.kt').read_text();self.assertIn('form?.clear();purchase?.clear()',s)
 def test_initial_read_does_not_retry_forever(self):
  self.assertIn('!ui.attempted',(K/'CatalogScreens.kt').read_text())
 def test_wizard_freezes_native_inputs_before_worker(self):
  s=(K/'PurchaseWizard.kt').read_text();self.assertIn('val parts=w.parts.map {PurchaseNativeInput',s);self.assertIn('val mode=w.mode;val sku=w.product',s)
 def test_main_navigation_is_connected(self):
  # Navigation refonte : 16 destinations (pages 0-10, 13-17).
  s=(K/'MainActivity.kt').read_text()
  self.assertIn('8 -> CatalogScreen(commerce,session.store.sector)',s)
  self.assertIn('16 -> PurchasesScreen(commerce,session.store.sector)',s)
 def test_shared_sku_price_is_store_scoped(self):
  s=(K/'LocalCommerce.kt').read_text();self.assertIn('COALESCE(i.price_override,f.default_price) effective_price',s);self.assertIn('WHERE i.store=? AND i.product=?',s)
 def test_legacy_command_change_allowlist_is_exact(self):
  import json
  reviewed=json.loads((ROOT/'evidence/BLOC03/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/BLOC05/reviewed-command-sha256.json').read_text())
  self.assertEqual({'addProduct','addSupply','receive','countStock','finishInventory'},set(reviewed))
 def test_receiving_only_navigation_is_authorized(self):
  # La page Achats est une destination propre (16) ; un rôle avec seulement
  # receive.validate y accède, et PurchasesScreen valide les réceptions.
  self.assertIn('8 -> "buy.write" in rights || "catalog.write" in rights || "receive.validate" in rights',(K/'AccessPolicy.kt').read_text())
  self.assertIn('16 -> "buy.write" in rights || "catalog.write" in rights || "receive.validate" in rights',(K/'AccessPolicy.kt').read_text())
  s=(K/'CatalogScreens.kt').read_text().split('@Composable fun PurchasesScreen(',1)[1]
  self.assertIn('val canReceive="receive.validate" in repository.actor.permissions',s)
if __name__=='__main__':unittest.main()
