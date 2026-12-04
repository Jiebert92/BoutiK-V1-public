from pathlib import Path
import unittest,sqlite3
ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'android-client/app/src/main/assets'
D=ROOT/'drafts/bloc3'
class CatalogSchemaStagedTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  for name in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql']:
   self.db.executescript((A/name).read_text())
  self.db.executescript((D/'catalog_schema.sql').read_text())
  self.db.execute("INSERT INTO products VALUES('p','Produit test','piece',100)")
  self.db.execute("INSERT INTO lots VALUES('lot','store')")
  self.db.execute("INSERT INTO supplies VALUES('s','lot','p','Fournisseur historique','F-1',' 02,500 ','cartons',30000,NULL)")
  self.db.executescript((D/'catalog_backfill.sql').read_text())
 def tearDown(self):self.db.close()
 def test_backfill_preserves_original_supply(self):
  self.assertEqual((' 02,500 ','cartons',30000),self.db.execute('SELECT native_qty,native_pack,ordered FROM supplies').fetchone())
 def test_backfill_does_not_invent_variants(self):
  self.assertEqual([('p','','{}')],self.db.execute('SELECT product,variant_key,attributes FROM catalog_items').fetchall())
 def test_backfill_does_not_guess_supplier_or_conversion(self):
  self.assertEqual(0,self.db.execute('SELECT count(*) FROM supplier_directory').fetchone()[0])
  self.assertEqual([('piece',1,1)],self.db.execute('SELECT label,numerator,denominator FROM catalog_packaging').fetchall())
 def test_optional_brand_model_category(self):
  self.assertEqual((None,None,None),self.db.execute('SELECT brand,model,category FROM catalog_families').fetchone())
 def test_variant_uniqueness(self):
  self.db.execute("INSERT INTO products VALUES('p2','Variante test','piece',100)")
  family=self.db.execute('SELECT family FROM catalog_items').fetchone()[0]
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO catalog_items(store,product,family,variant_key,attributes) VALUES('store','p2',?,'','{}')",(family,))
 def test_category_cycle_denied(self):
  self.db.execute("INSERT INTO catalog_categories(id,store,name) VALUES('a','store','A')")
  self.db.execute("INSERT INTO catalog_categories(id,store,name,parent) VALUES('b','store','B','a')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'CATEGORY_CYCLE'):self.db.execute("UPDATE catalog_categories SET parent='b' WHERE id='a'")
 def test_cross_store_category_parent_denied(self):
  self.db.execute("INSERT INTO catalog_categories(id,store,name) VALUES('a','store','A')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO catalog_categories(id,store,name,parent) VALUES('b','other','B','a')")
 def test_packaging_dimension_mismatch_denied(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'CONVERSION_DIMENSION_MISMATCH'):
   self.db.execute("INSERT INTO catalog_packaging(id,store,product,label,base_unit,numerator,denominator,kind) VALUES('pack','store','p','Boîte','metre',12,1,'DETERMINISTIC')")
 def test_valid_packaging(self):
  self.db.execute("INSERT INTO catalog_packaging(id,store,product,label,base_unit,numerator,denominator,kind) VALUES('pack','store','p','Boîte','piece',12,1,'DETERMINISTIC')")
  self.assertEqual((12,1),self.db.execute("SELECT numerator,denominator FROM catalog_packaging WHERE id='pack'").fetchone())
 def test_lot_cannot_change_store_through_details(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'LOT_STORE_CONFLICT'):self.db.execute("INSERT INTO purchase_lot_details(store,lot,label,mode) VALUES('other','lot','Lot','DIRECT')")
 def test_supplier_must_belong_to_same_store(self):
  self.db.execute("INSERT INTO supplier_directory(id,store,name) VALUES('f','other','Fournisseur test')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO purchase_supply_details(supply,store,product,supplier_id) VALUES('s','store','p','f')")
 def test_native_snapshot_cannot_be_rewritten(self):
  self.db.execute("INSERT INTO purchase_supply_details(supply,store,product) VALUES('s','store','p')")
  self.db.execute("INSERT INTO purchase_native_parts(supply,position,entered_quantity,entered_packaging,base_unit,numerator,denominator,kind) VALUES('s',0,'2','cartons','piece',12,1,'DETERMINISTIC')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'NATIVE_HISTORY_IMMUTABLE'):self.db.execute("UPDATE purchase_native_parts SET entered_quantity='3'")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'NATIVE_HISTORY_IMMUTABLE'):self.db.execute('DELETE FROM purchase_native_parts')
 def test_two_suppliers_same_lot_allowed(self):
  for f in ['f1','f2']:self.db.execute("INSERT INTO supplier_directory(id,store,name) VALUES(?,'store',?)",(f,f))
  self.db.execute("INSERT INTO supplies VALUES('s2','lot','p','Autre','F-2','1','boite',12000,NULL)")
  self.db.execute("INSERT INTO purchase_supply_details(supply,store,product,supplier_id) VALUES('s','store','p','f1')")
  self.db.execute("INSERT INTO purchase_supply_details(supply,store,product,supplier_id) VALUES('s2','store','p','f2')")
  self.assertEqual(2,self.db.execute('SELECT count(DISTINCT supplier_id) FROM purchase_supply_details').fetchone()[0])
 def test_exhausted_variant_can_remain_without_stock(self):
  self.assertEqual(1,self.db.execute('SELECT count(*) FROM catalog_items').fetchone()[0])
  self.assertEqual(0,self.db.execute('SELECT count(*) FROM movements').fetchone()[0])
 def test_archive_preserves_item_and_supply_history(self):
  self.db.execute("UPDATE catalog_items SET archived=1 WHERE product='p'")
  self.assertEqual(1,self.db.execute('SELECT count(*) FROM catalog_items').fetchone()[0])
  self.assertEqual(1,self.db.execute('SELECT count(*) FROM supplies').fetchone()[0])
 def test_same_legacy_product_in_two_stores_preserves_id(self):
  self.db.execute("INSERT INTO lots VALUES('lot2','other')")
  self.db.execute("INSERT INTO supplies VALUES('s2','lot2','p','Autre fournisseur','F-2','1','boite',12000,NULL)")
  self.db.executescript((D/'catalog_backfill.sql').read_text())
  self.assertEqual([('other','p'),('store','p')],self.db.execute('SELECT store,product FROM catalog_items ORDER BY store').fetchall())
 def test_no_destructive_statement_in_staged_backfill(self):
  text=(D/'catalog_backfill.sql').read_text().upper()
  self.assertNotIn('UPDATE ',text);self.assertNotIn('DELETE ',text);self.assertNotIn('DROP ',text)
 def test_active_schema_matches_prepared_schema(self):
  active=(A/'catalog_schema.sql').read_text().splitlines()[1:]
  prepared=(D/'catalog_schema.sql').read_text().splitlines()[1:]
  self.assertEqual(prepared,active)
 def test_backfill_is_retry_safe(self):
  self.db.executescript((D/'catalog_backfill.sql').read_text())
  self.assertEqual(1,self.db.execute('SELECT count(*) FROM catalog_items').fetchone()[0])
 def test_base_unit_cannot_be_rewritten(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'CATALOG_IDENTITY_IMMUTABLE'):self.db.execute("UPDATE catalog_families SET base_unit='metre'")
 def test_variant_identity_cannot_be_rewritten(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'CATALOG_IDENTITY_IMMUTABLE'):self.db.execute("UPDATE catalog_items SET variant_key='fake'")
 def test_supplier_scope_cannot_be_rewritten(self):
  self.db.execute("INSERT INTO supplier_directory(id,store,name) VALUES('f','store','F')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'CATALOG_IDENTITY_IMMUTABLE'):self.db.execute("UPDATE supplier_directory SET store='other'")
 def test_original_supply_quantity_cannot_be_rewritten(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'NATIVE_HISTORY_IMMUTABLE'):self.db.execute("UPDATE supplies SET native_qty='999'")
 def test_catalogue_uses_archive_not_delete(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'CATALOG_ARCHIVE_REQUIRED'):self.db.execute('DELETE FROM catalog_items')
 def test_supplier_uses_archive_not_delete(self):
  self.db.execute("INSERT INTO supplier_directory(id,store,name) VALUES('f','store','F')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'CATALOG_ARCHIVE_REQUIRED'):self.db.execute('DELETE FROM supplier_directory')
 def test_packaging_update_checks_dimension(self):
  self.db.execute("INSERT INTO catalog_packaging(id,store,product,label,base_unit,numerator,denominator,kind) VALUES('pack','store','p','Boîte','piece',12,1,'DETERMINISTIC')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'CONVERSION_DIMENSION_MISMATCH'):self.db.execute("UPDATE catalog_packaging SET base_unit='metre' WHERE id='pack'")
 def test_packaging_revision_does_not_change_native_snapshot(self):
  self.db.execute("INSERT INTO catalog_packaging(id,store,product,label,base_unit,numerator,denominator,kind) VALUES('pack','store','p','Boîte','piece',12,1,'DETERMINISTIC')")
  self.db.execute("INSERT INTO purchase_supply_details(supply,store,product) VALUES('s','store','p')")
  self.db.execute("INSERT INTO purchase_native_parts(supply,position,entered_quantity,entered_packaging,packaging_id,packaging_revision,base_unit,numerator,denominator,kind) VALUES('s',0,'2','Boîte','pack',1,'piece',12,1,'DETERMINISTIC')")
  self.db.execute("UPDATE catalog_packaging SET numerator=24,revision=2 WHERE id='pack'")
  self.assertEqual((12,1),self.db.execute('SELECT numerator,packaging_revision FROM purchase_native_parts').fetchone())
 def test_purchase_details_are_immutable(self):
  self.db.execute("INSERT INTO purchase_supply_details(supply,store,product) VALUES('s','store','p')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'NATIVE_HISTORY_IMMUTABLE'):self.db.execute('UPDATE purchase_supply_details SET purchase_amount=123')
 def test_lot_can_mix_direct_and_tracked_lines(self):
  self.db.execute("INSERT INTO purchase_lot_details(store,lot,label,mode) VALUES('store','lot','Lot','TRACKED')")
  self.db.execute("UPDATE purchase_lot_details SET mode='MIXED' WHERE lot='lot'")
  self.assertEqual('MIXED',self.db.execute('SELECT mode FROM purchase_lot_details').fetchone()[0])
if __name__=='__main__':unittest.main()
