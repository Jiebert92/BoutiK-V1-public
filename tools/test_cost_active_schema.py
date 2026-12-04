from pathlib import Path
import unittest,sqlite3
ROOT=Path(__file__).resolve().parents[1];A=ROOT/'android-client/app/src/main/assets'
class ActiveCostSchemaTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  for name in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql','catalog_schema.sql','cost_schema.sql']:self.db.executescript((A/name).read_text())
  self.db.execute("INSERT INTO products VALUES('p','Produit','piece',100)");self.db.execute("INSERT INTO lots VALUES('lot','store')");self.db.execute("INSERT INTO supplies VALUES('s','lot','p','F','F','1','piece',1000,NULL)")
 def tearDown(self):self.db.close()
 def source(self,id='cf',nature='ACTUAL'):
  self.db.execute("INSERT INTO cost_sources VALUES('store',?,?,'OPERATING','Loyer',100,'2025-01-01','2025-12-31',NULL,'a','2026-01-01','Test',?)",(id,id,nature))
 def reference(self,method='ROLLING_ACTUAL',effective='2026-01-01'):
  self.db.execute("INSERT INTO cost_reference_versions VALUES('store','k',?,'2025-01-01','2025-12-31',?,100,1000,'1','10','{}',0,0,'a','2026-01-01','Test')",(method,effective))
 def test_budget_cannot_feed_actual_reference(self):
  self.source(nature='BUDGET');self.reference()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_REFERENCE_SOURCE_INVALID'):self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k','cf')")
 def test_actual_cannot_feed_budget_reference(self):
  self.source();self.reference('BUDGET_ANNUAL','2025-01-01')
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_REFERENCE_SOURCE_INVALID'):self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k','cf')")
 def test_budget_reference_can_publish(self):
  self.source(nature='BUDGET');self.reference('BUDGET_ANNUAL','2025-01-01');self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k','cf')");self.db.execute('UPDATE cost_reference_versions SET sealed=1')
  self.assertEqual(1,self.db.execute('SELECT sealed FROM cost_reference_versions').fetchone()[0])
 def test_void_preserves_original_source(self):
  self.source();self.db.execute("INSERT INTO cost_source_voids VALUES('store','cf','a','2026-01-02','Correction')")
  self.assertEqual(100,self.db.execute('SELECT amount FROM cost_sources').fetchone()[0])
 def test_void_record_is_immutable(self):
  self.source();self.db.execute("INSERT INTO cost_source_voids VALUES('store','cf','a','2026-01-02','Correction')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute('DELETE FROM cost_source_voids')
 def test_landed_version_is_immutable(self):
  self.db.execute("INSERT INTO cost_landed_versions VALUES('store','c','s',100,0,1000,'ACCEPTED','100','1','{}','a','2026-01-01','Test')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute('UPDATE cost_landed_versions SET fees=1')
 def test_landed_wrong_store_denied(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_SUPPLY_SCOPE_MISMATCH'):self.db.execute("INSERT INTO cost_landed_versions VALUES('other','c','s',100,0,1000,'ACCEPTED','100','1','{}','a','2026-01-01','Test')")
 def test_company_shares_do_not_change_source_amount(self):
  self.source();self.db.execute("INSERT INTO cost_company_shares VALUES('store','cf','other',40,'2','1')")
  self.assertEqual(100,self.db.execute('SELECT amount FROM cost_sources').fetchone()[0])
 def test_company_share_history_is_immutable(self):
  self.source();self.db.execute("INSERT INTO cost_company_shares VALUES('store','cf','other',40,'2','1')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute('UPDATE cost_company_shares SET amount=0')
 def test_closed_period_blocks_retroactive_reference(self):
  self.source();self.reference();self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k','cf')");self.db.execute('UPDATE cost_reference_versions SET sealed=1')
  self.db.execute("INSERT INTO cost_period_closures VALUES('store','closed','2026-01-01','2026-01-31','k','FIFO','{}',?,'a','2026-02-01','Test')",('0'*64,))
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_PERIOD_CLOSED'):self.db.execute("INSERT INTO cost_reference_versions VALUES('store','new','ROLLING_ACTUAL','2025-01-01','2025-12-31','2026-01-15',0,1000,'0','1','{}',0,0,'a','2026-01-01','Test')")
if __name__=='__main__':unittest.main()
