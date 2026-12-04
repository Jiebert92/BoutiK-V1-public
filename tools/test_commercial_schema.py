from pathlib import Path
import sqlite3,unittest
ROOT=Path(__file__).resolve().parents[1];A=ROOT/'android-client/app/src/main/assets'
SCHEMAS=['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql','catalog_schema.sql','cost_schema.sql','stock_schema.sql','commercial_schema.sql']
class CommercialSchemaTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.row_factory=sqlite3.Row;self.db.execute('PRAGMA foreign_keys=ON')
  for n in SCHEMAS:self.db.executescript((A/n).read_text())
  self.db.execute("INSERT INTO operations VALUES('op','a','u','d','f','{}','2026-11-21')")
  self.db.execute("INSERT INTO customers VALUES('c','Client',1000)");self.db.execute("INSERT INTO customer_stores VALUES('c','a')")
  self.db.execute("INSERT INTO products VALUES('p','Produit','piece',100)");self.db.execute("INSERT INTO lots VALUES('lot','a')");self.db.execute("INSERT INTO supplies VALUES('s','lot','p','F','F','10','piece',10000,NULL)")
  self.db.execute("INSERT INTO sales VALUES('sale','op','a','c',1000)");self.db.execute("INSERT INTO sale_lines VALUES('line','sale','s',10000,100,1000)")
  self.db.execute("INSERT INTO cash_sessions VALUES('cash','a','u','d',1000,'op','now')")
 def tearDown(self):self.db.close()
 def balance(self):return dict(self.db.execute("SELECT * FROM sale_balances WHERE id='sale'").fetchone())
 def pay(self,amount,id='pay'):self.db.execute("INSERT INTO payments VALUES(?,'op','sale','CASH',?)",(id,amount))
 def note(self,amount,id='note',store='a',kind='ADJUSTMENT'):self.db.execute("INSERT INTO sale_credit_notes VALUES(?,?,'sale',?,?,'{}','u','now','Test','op')",(id,store,amount,kind))
 def refund(self,amount,id='refund'):self.db.execute("INSERT INTO sale_refunds VALUES(?,'a','sale',?,'CASH','{}','u','now','Test','op')",(id,amount))
 def wallet(self,amount,kind='DEPOSIT',id='wallet',sale=None,reservation=None,store='a'):
  self.db.execute("INSERT INTO customer_wallet VALUES(?,?,'c',?,?,?,?,'u','now','Test','op')",(id,store,amount,kind,sale,reservation))
 def reserve(self):self.db.execute("INSERT INTO customer_reservations VALUES('r','a','c','2026-11-22','CREATED',0,300,'u','now','Test',NULL,'op')")
 def test_initial_due(self):self.assertEqual(1000,self.balance()['due'])
 def test_payment_reduces_due(self):self.pay(300);self.assertEqual(700,self.balance()['due'])
 def test_credit_reduces_due_without_cash(self):self.note(200);self.assertEqual(800,self.balance()['due']);self.assertEqual(0,self.balance()['refundable'])
 def test_credit_on_paid_invoice_creates_refundable(self):self.pay(1000);self.note(200);self.assertEqual(200,self.balance()['refundable'])
 def test_refund_reduces_refundable(self):self.pay(1000);self.note(300);self.refund(100);self.assertEqual(200,self.balance()['refundable'])
 def test_double_refund_denied(self):
  self.pay(1000);self.note(200);self.refund(200)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_REFUND_EXCEEDED'):self.refund(1,'r2')
 def test_unpaid_sale_cannot_refund(self):
  self.note(200)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_REFUND_EXCEEDED'):self.refund(1)
 def test_credit_limit(self):
  self.note(700)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CREDIT_EXCEEDED'):self.note(301,'n2')
 def test_credit_store_scope(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CREDIT_EXCEEDED'):self.note(1,store='b')
 def test_settlement_after_credit_cannot_overpay(self):
  self.note(500)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'OVERPAYMENT'):self.pay(501)
 def test_wallet_deposit_does_not_pay_invoice(self):self.wallet(300);self.assertEqual(1000,self.balance()['due'])
 def test_wallet_application_reduces_due(self):self.wallet(300);self.wallet(-300,'APPLY','apply','sale');self.assertEqual(700,self.balance()['due']);self.assertEqual(0,self.balance()['cash_paid'])
 def test_wallet_cannot_overdraw(self):
  self.wallet(100)
  with self.assertRaises(sqlite3.IntegrityError):self.wallet(-101,'REFUND','refund')
 def test_wallet_store_scope(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CUSTOMER_SCOPE'):self.wallet(100,store='b')
 def test_wallet_application_cannot_overpay(self):
  self.wallet(2000)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'OVERPAYMENT'):self.wallet(-1001,'APPLY','apply','sale')
 def test_wallet_earmarked_for_reservation(self):
  self.wallet(500);self.reserve()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_WALLET_RESERVED'):self.wallet(-201,'REFUND','refund')
 def test_reservation_can_use_own_earmark(self):self.wallet(500);self.reserve();self.wallet(-300,'APPLY','apply','sale','r');self.assertEqual(700,self.balance()['due'])
 def test_return_cumulative_quantity_limit(self):
  self.note(1000,kind='RETURN');self.db.execute("INSERT INTO sale_returns VALUES('return','note','line',10000,'TO_DECIDE',1000)");self.note(0,'n2',kind='RETURN')
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_RETURN_EXCEEDED'):self.db.execute("INSERT INTO sale_returns VALUES('r2','n2','line',1,'TO_DECIDE',0)")
 def test_return_note_scope(self):
  self.note(100)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_RETURN_SCOPE'):self.db.execute("INSERT INTO sale_returns VALUES('r','note','line',1000,'AVAILABLE',100)")
 def test_zero_credit_physical_return(self):self.note(0,kind='RETURN');self.db.execute("INSERT INTO sale_returns VALUES('r','note','line',1,'TO_DECIDE',0)");self.assertEqual(1000,self.balance()['net_total'])
 def test_validated_invoice_unchanged(self):
  self.db.execute("INSERT INTO invoices VALUES('i','sale','original')");self.note(100);self.assertEqual('original',self.db.execute('SELECT snapshot FROM invoices').fetchone()[0])
 def test_credit_note_immutable(self):
  self.note(100)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE_VALIDATED_DATA'):self.db.execute('DELETE FROM sale_credit_notes')
 def test_wallet_immutable(self):
  self.wallet(100)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE_VALIDATED_DATA'):self.db.execute('UPDATE customer_wallet SET amount=1')
 def test_cash_scope(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CASH_SCOPE'):self.db.execute("INSERT INTO commercial_cash VALUES('m','b','cash','CASH',100,'DEPOSIT','ref','u','now','Test','op')")
 def test_cash_closed_scope(self):
  self.db.execute("INSERT INTO cash_closures VALUES('close','cash','op','{}','{}','{}','Test','now')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CASH_SCOPE'):self.db.execute("INSERT INTO commercial_cash VALUES('m','a','cash','CASH',100,'DEPOSIT','ref','u','now','Test','op')")
 def test_reservation_revision(self):
  self.reserve()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_RESERVATION_CHANGED'):self.db.execute("UPDATE customer_reservations SET status='READY',revision=2")
 def test_collected_reservation_cannot_cancel(self):
  self.reserve();self.db.execute("UPDATE customer_reservations SET status='COLLECTED',revision=1,sale='sale'")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_RESERVATION_CHANGED'):self.db.execute("UPDATE customer_reservations SET status='CANCELLED',revision=2")
 def test_credit_approval_requires_pending(self):
  self.db.execute("INSERT INTO credit_requests VALUES('q','a','c',100,'2026-11-22','REQUESTED',0,'u','now','Test')");self.db.execute("UPDATE credit_requests SET status='APPROVED',revision=1")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_APPROVAL_CHANGED'):self.db.execute("UPDATE credit_requests SET status='REJECTED',revision=2")
 def test_credit_approval_one_use(self):
  self.db.execute("INSERT INTO credit_requests VALUES('q','a','c',100,'2026-11-22','APPROVED',0,'u','now','Test')");self.db.execute("INSERT INTO credit_uses VALUES('q','sale','op')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO credit_uses VALUES('q','sale','op')")
 def test_credit_approval_customer_scope(self):
  self.db.execute("INSERT INTO credit_requests VALUES('q','b','c',100,'2026-11-22','APPROVED',0,'u','now','Test')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_APPROVAL_INVALID'):self.db.execute("INSERT INTO credit_uses VALUES('q','sale','op')")
if __name__=='__main__':unittest.main()
