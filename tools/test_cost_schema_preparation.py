from pathlib import Path
import unittest,sqlite3
ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'android-client/app/src/main/assets'
D=ROOT/'drafts/bloc4'
class CostSchemaPreparationTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  for name in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql','catalog_schema.sql']:self.db.executescript((A/name).read_text())
  self.db.executescript((D/'cost_schema.sql').read_text())
  self.db.execute("INSERT INTO products VALUES('p','Test','piece',100)")
  self.db.execute("INSERT INTO lots VALUES('lot','store')")
  self.db.execute("INSERT INTO supplies VALUES('s','lot','p','Fournisseur','F','1','piece',1000,NULL)")
 def tearDown(self):self.db.close()
 def source(self,id='charge',kind='DIRECT',amount=100,key=None,store='store',start='2025-01-01',end='2025-12-31'):
  self.db.execute('INSERT INTO cost_sources VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',(store,id,key or id,kind,'Test',amount,start,end,None,'actor','2026-01-01','Motif'))
 def allocation_run(self,id='run',source='charge'):
  self.db.execute("INSERT INTO cost_direct_runs VALUES('store',?,?,'PURCHASE_VALUE','XAF','{}','LARGEST_REMAINDER_STABLE_ID',0,'actor','2026-01-01','Motif')",(id,source))
 def share(self,amount=100,supply='s'):
  self.db.execute("INSERT INTO cost_direct_shares VALUES('store','run',?,?,?,?)",(supply,amount,str(amount),'1'))
 def reference(self,id='k1',amount=100):
  self.db.execute("INSERT INTO cost_reference_versions VALUES('store',?,'ROLLING_ACTUAL','2025-01-01','2025-12-31','2026-01-01',?,1000,'1','10','{}',0,0,'actor','2026-01-01','Motif')",(id,amount))
 def publish(self):
  self.source('operating','OPERATING');self.reference();self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k1','operating')");self.db.execute("UPDATE cost_reference_versions SET sealed=1 WHERE id='k1'")
 def close(self):
  self.db.execute("INSERT INTO cost_period_closures VALUES('store','close','2026-01-01','2026-01-31','k1','WEIGHTED_AVERAGE','{}',?,'actor','2026-02-01','Motif')",('0'*64,))
 def test_no_double_count_same_source_as_direct_and_operating(self):
  self.source(key='invoice-transport')
  with self.assertRaises(sqlite3.IntegrityError):self.source('other','OPERATING',key='invoice-transport')
 def test_direct_source_cannot_feed_operating_reference(self):
  self.source();self.reference()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_REFERENCE_SOURCE_INVALID'):self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k1','charge')")
 def test_operating_source_cannot_feed_direct_cost(self):
  self.source(kind='OPERATING')
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_DIRECT_SOURCE_REQUIRED'):self.allocation_run()
 def test_source_history_immutable(self):
  self.source()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute('UPDATE cost_sources SET amount=0')
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute('DELETE FROM cost_sources')
 def test_direct_shares_must_reconcile_before_seal(self):
  self.source();self.allocation_run();self.share(99)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_RECONCILIATION_FAILED'):self.db.execute('UPDATE cost_direct_runs SET sealed=1')
 def test_direct_exact_total_can_seal(self):
  self.source();self.allocation_run();self.share();self.db.execute('UPDATE cost_direct_runs SET sealed=1')
  self.assertEqual(1,self.db.execute('SELECT sealed FROM cost_direct_runs').fetchone()[0])
 def test_no_second_allocation_for_same_source(self):
  self.source();self.allocation_run()
  with self.assertRaises(sqlite3.IntegrityError):self.allocation_run('other')
 def test_direct_scope_is_checked(self):
  self.source();self.allocation_run();self.db.execute("INSERT INTO lots VALUES('other-lot','other')")
  self.db.execute("INSERT INTO supplies VALUES('other-s','other-lot','p','F','F','1','piece',1000,NULL)")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_SUPPLY_SCOPE_MISMATCH'):self.share(supply='other-s')
 def test_sealed_allocation_cannot_change(self):
  self.source();self.allocation_run();self.share();self.db.execute('UPDATE cost_direct_runs SET sealed=1')
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute('UPDATE cost_direct_runs SET sealed=0')
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute('UPDATE cost_direct_shares SET amount=0')
 def test_reference_total_must_match_sources(self):
  self.source('operating','OPERATING');self.reference(amount=99);self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k1','operating')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_RECONCILIATION_FAILED'):self.db.execute('UPDATE cost_reference_versions SET sealed=1')
 def test_published_reference_is_immutable(self):
  self.publish()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute('UPDATE cost_reference_versions SET operating_total=200')
 def test_cannot_add_charge_to_published_reference(self):
  self.publish();self.source('new','OPERATING')
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_REFERENCE_SOURCE_INVALID'):self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k1','new')")
 def test_source_outside_reference_horizon_denied(self):
  self.source('late','OPERATING',start='2026-01-01',end='2026-01-31');self.reference()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_REFERENCE_SOURCE_INVALID'):self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k1','late')")
 def test_reference_cross_store_source_denied(self):
  self.source('other','OPERATING',store='other');self.reference()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_REFERENCE_SOURCE_INVALID'):self.db.execute("INSERT INTO cost_reference_sources VALUES('store','k1','other')")
 def test_unpublished_reference_cannot_close_period(self):
  self.reference()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_REFERENCE_UNPUBLISHED'):self.close()
 def test_closed_period_snapshot_immutable(self):
  self.publish();self.close()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_HISTORY_IMMUTABLE'):self.db.execute("UPDATE cost_period_closures SET snapshot_json='changed'")
 def test_closed_period_refuses_new_charge(self):
  self.publish();self.close()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_PERIOD_CLOSED'):self.source('late','OPERATING',start='2026-01-15',end='2026-01-20')
 def test_closure_overlap_denied(self):
  self.publish();self.close()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COST_CLOSURE_OVERLAP'):self.db.execute("INSERT INTO cost_period_closures VALUES('store','other-close','2026-01-31','2026-02-28','k1','FIFO','{}',?,'actor','2026-03-01','Motif')",('0'*64,))
 def test_prepared_schema_does_not_add_payment(self):
  self.publish()
  tables={r[0] for r in self.db.execute("SELECT name FROM sqlite_master WHERE type='table' AND name LIKE 'cost_%'")}
  self.assertEqual({'cost_sources','cost_direct_runs','cost_direct_shares','cost_reference_versions','cost_reference_sources','cost_period_closures'},tables)
 def test_cost_schema_is_activated_in_application(self):
  self.assertIn('cost_schema.sql',(ROOT/'android-client/app/src/main/java/cm/multicommerce/client/LocalCommerce.kt').read_text())
if __name__=='__main__':unittest.main()
