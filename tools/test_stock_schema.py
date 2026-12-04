from pathlib import Path
import sqlite3,unittest
ROOT=Path(__file__).resolve().parents[1];A=ROOT/'android-client/app/src/main/assets'
class StockSchemaTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  for name in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql','catalog_schema.sql','cost_schema.sql','stock_schema.sql']:self.db.executescript((A/name).read_text())
  self.db.execute("INSERT INTO products VALUES('p','Produit','piece',100)");self.db.execute("INSERT INTO lots VALUES('lot','a')");self.db.execute("INSERT INTO lots VALUES('target-lot','b')")
  self.db.execute("INSERT INTO supplies VALUES('s','lot','p','F','F','10','piece',10000,NULL)");self.db.execute("INSERT INTO supplies VALUES('target','target-lot','p','F','F','10','piece',10000,NULL)")
  self.db.execute("INSERT INTO operations VALUES('op','a','u','d','f','{}','2026-11-21')")
 def tearDown(self):self.db.close()
 def move(self,qty,bucket='TO_DECIDE',sid='s',store='a'):
  self.db.execute('INSERT INTO movements VALUES(?,?,?,?,?,?,?)',(str(self.db.total_changes),'op',store,sid,bucket,qty,'Test'))
 def risk(self,qty=1000,store='a'):
  self.db.execute("INSERT INTO stock_risks VALUES('risk',?,'s',?,'QUALITY','AVAILABLE',NULL,'u','2026-11-21','Test','{}','op')",(store,qty))
 def decision(self,qty=1000,outcome='LOSS',id='decision'):
  self.db.execute("INSERT INTO stock_risk_decisions VALUES(?,'risk',?,?,'u','2026-11-21','Test','{}','op')",(id,qty,outcome))
 def transfer(self):
  self.db.execute("INSERT INTO stock_transfers VALUES('t','a','b','REQUESTED',0,0,'u','2026-11-21','2026-11-21','Test','op')")
  self.db.execute("INSERT INTO stock_transfer_lines VALUES('t','line','s','p',10000,1,'target','target-lot','{}')")
 def dispatch(self):
  self.transfer();self.db.execute("UPDATE stock_transfers SET status='ACCEPTED',revision=1 WHERE id='t'");self.db.execute("UPDATE stock_transfers SET status='DISPATCHED',revision=2 WHERE id='t'")
 def test_risk_scope(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_SCOPE_INVALID'):self.risk(store='b')
 def test_risk_immutable(self):
  self.risk()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_HISTORY_IMMUTABLE'):self.db.execute('DELETE FROM stock_risks')
 def test_risk_decision_over_limit(self):
  self.risk()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_RISK_QUANTITY_EXCEEDED'):self.decision(1001)
 def test_risk_partial_decisions(self):
  self.risk();self.decision(400);self.decision(600,id='d2');self.assertEqual(1000,self.db.execute('SELECT SUM(quantity) FROM stock_risk_decisions').fetchone()[0])
 def test_pending_cannot_be_taken_without_decision(self):
  self.move(1000);self.risk()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_RISK_DECISION_REQUIRED'):self.move(-1)
 def test_pending_decision_releases_floor(self):
  self.move(1000);self.risk();self.decision();self.move(-1000);self.assertEqual(0,self.db.execute('SELECT SUM(qty) FROM movements').fetchone()[0])
 def test_unassigned_receipt_pending_remains_usable(self):
  self.move(1500);self.risk();self.move(-500);self.assertEqual(1000,self.db.execute('SELECT SUM(qty) FROM movements').fetchone()[0])
 def test_decision_is_immutable(self):
  self.risk();self.decision()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_HISTORY_IMMUTABLE'):self.db.execute('UPDATE stock_risk_decisions SET quantity=0')
 def test_transfer_requires_different_stores(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO stock_transfers VALUES('t','a','a','REQUESTED',0,0,'u','now','now','Test','op')")
 def test_transfer_must_be_accepted(self):
  self.transfer()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_TRANSFER_TRANSITION_INVALID'):self.db.execute("UPDATE stock_transfers SET status='DISPATCHED',revision=1")
 def test_transfer_revision_is_optimistic(self):
  self.transfer()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_TRANSFER_TRANSITION_INVALID'):self.db.execute("UPDATE stock_transfers SET status='ACCEPTED',revision=2")
 def test_dispatched_transfer_cannot_cancel(self):
  self.dispatch()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_TRANSFER_TRANSITION_INVALID'):self.db.execute("UPDATE stock_transfers SET status='CANCELLED',revision=3")
 def test_receipt_requires_dispatch(self):
  self.transfer()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_TRANSFER_NOT_DISPATCHED'):self.db.execute("INSERT INTO stock_transfer_receipts VALUES('r','line',1000,0,0,'u','now','Test','op')")
 def test_transfer_overreceipt(self):
  self.dispatch()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_TRANSFER_OVER_RECEIPT'):self.db.execute("INSERT INTO stock_transfer_receipts VALUES('r','line',10001,0,0,'u','now','Test','op')")
 def test_transfer_partial_receipts(self):
  self.dispatch();self.db.execute("INSERT INTO stock_transfer_receipts VALUES('r','line',3000,1000,1000,'u','now','Test','op')");self.db.execute("INSERT INTO stock_transfer_receipts VALUES('r2','line',5000,0,0,'u','now','Test','op')")
  self.assertEqual(10000,self.db.execute('SELECT SUM(accepted+pending+quarantine) FROM stock_transfer_receipts').fetchone()[0])
 def test_old_receipt_path_cannot_duplicate_transfer_stock(self):
  self.dispatch()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_TRANSFER_RECEIPT_REQUIRED'):self.db.execute("INSERT INTO receipts VALUES('r','op','target',1000,1000,0,0)")
 def test_transfer_receipt_path_matches_control(self):
  self.dispatch();self.db.execute("INSERT INTO stock_transfer_receipts VALUES('tr','line',1000,500,500,'u','now','Test','op')");self.db.execute("INSERT INTO receipts VALUES('r','op','target',2000,1000,0,1000)")
  self.assertEqual(2000,self.db.execute('SELECT received FROM receipts').fetchone()[0])
 def test_transfer_line_immutable(self):
  self.transfer()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_HISTORY_IMMUTABLE'):self.db.execute('UPDATE stock_transfer_lines SET quantity=1')
 def test_transfer_receipt_immutable(self):
  self.dispatch();self.db.execute("INSERT INTO stock_transfer_receipts VALUES('r','line',1000,0,0,'u','now','Test','op')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_HISTORY_IMMUTABLE'):self.db.execute('DELETE FROM stock_transfer_receipts')
 def test_initialization_once(self):
  self.db.execute("INSERT INTO stock_initializations VALUES('a','i','u','now','Test','[]','op')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO stock_initializations VALUES('a','i2','u','now','Test','[]','op')")
 def test_location_scope(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_SCOPE_INVALID'):self.db.execute("INSERT INTO stock_locations VALUES('b','s','zone','bin')")
 def stocktake(self):
  self.db.execute("INSERT INTO stocktake_sessions VALUES('i','a','Test','FULL','','DRAFT',0,'u','now','now','op')");self.db.execute("INSERT INTO stocktake_lines VALUES('i','s','AVAILABLE',1000,1,NULL,'')")
 def test_stocktake_closed_is_immutable(self):
  self.stocktake();self.db.execute("UPDATE stocktake_sessions SET status='VALIDATED'")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCKTAKE_CLOSED'):self.db.execute("UPDATE stocktake_lines SET counted=1")
 def test_stocktake_line_scope(self):
  self.stocktake()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_SCOPE_INVALID'):self.db.execute("INSERT INTO stocktake_lines VALUES('i','target','AVAILABLE',0,0,NULL,'')")
 def test_stocktake_cannot_delete(self):
  self.stocktake()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'STOCK_HISTORY_IMMUTABLE'):self.db.execute('DELETE FROM stocktake_sessions')
 def test_new_schema_preserves_old_supply(self):
  self.assertEqual(('10','piece',10000),self.db.execute("SELECT native_qty,native_pack,ordered FROM supplies WHERE id='s'").fetchone())
if __name__=='__main__':unittest.main()
