import unittest,tempfile,sqlite3,json
from pathlib import Path
from dataclasses import replace
from kernel import Actor,RuleError
from accounts_kernel import AccountKernel
P=frozenset(['catalog.write','customers.write','buy.write','receive.validate','sale.validate','sale.read','credit.allow','payment.receive','sale.draft','cash.open','cash.use','cash.read','cash.close','accounts.read'])
A=Actor('owner','OWNER','A',frozenset(['BPR']),P)
class AccountTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.path=str(Path(self.tmp.name)/'accounts.db');self.k=AccountKernel(self.path)
  self.k.add_product(A,'BPR','p','p','Article test','unité',1000)
  self.k.supply(A,'BPR','s','s','l','p','f','F','20','pièces',20000)
  self.k.receive(A,'BPR','r','s',20000,20000,0,0,'Reçu')
  self.sid=self.k.open_cash(A,'BPR','open',5000)['session']
  self.k.add_customer(A,'BPR','c','c','Client test',3000)
 def tearDown(self):self.k.close();self.tmp.cleanup()
 def sale(self,op='sale',paid=400,customer='c',actor=A):
  return self.k.sale(actor,'BPR',op,[{'supply':'s','qty':1000,'price':1000}],[{'method':'CASH','amount':paid}] if paid else [],customer=customer)
 def pay(self,sale,op='pay',amount=200,method='CASH'):
  return self.k.settle(A,'BPR',op,sale['sale'],method,amount,'Règlement test')
 def test_partial_sale_statement(self):
  self.sale();st=self.k.statement(A,'BPR','c');self.assertEqual(st['closing'],600);self.assertEqual([(e['before'],e['after']) for e in st['entries']],[(0,1000),(1000,600)])
 def test_full_credit(self):self.sale(paid=0);self.assertEqual(self.k.statement(A,'BPR','c')['closing'],1000)
 def test_full_payment_identified(self):self.sale(paid=1000);self.assertEqual(self.k.statement(A,'BPR','c')['closing'],0)
 def test_anonymous_partial_denied(self):
  with self.assertRaisesRegex(RuleError,'IDENTIFIED'):self.sale(customer=None)
  self.assertEqual(self.k.stock('s'),20000)
 def test_anonymous_full_no_account(self):
  self.sale(paid=1000,customer=None);self.assertEqual(self.k.rows('SELECT * FROM account_entries'),[])
 def test_credit_permission(self):
  with self.assertRaisesRegex(RuleError,'PERMISSION'):self.sale(actor=replace(A,permissions=P-{'credit.allow'}))
 def test_credit_limit(self):
  for n in range(3):self.sale(op='s'+str(n),paid=0)
  with self.assertRaisesRegex(RuleError,'LIMIT'):self.sale(op='s4',paid=0)
  self.assertEqual(self.k.stock('s'),17000)
 def test_settlement_statement(self):
  sale=self.sale();self.pay(sale);self.assertEqual(self.k.statement(A,'BPR','c')['closing'],400)
 def test_settlement_never_moves_stock(self):
  sale=self.sale();before=self.k.stock('s');self.pay(sale);self.assertEqual(self.k.stock('s'),before)
 def test_invoice_immutable_after_settlement(self):
  sale=self.sale();before=self.k.one('SELECT snapshot FROM invoices WHERE sale=?',(sale['sale'],))['snapshot'];self.pay(sale)
  self.assertEqual(self.k.one('SELECT snapshot FROM invoices WHERE sale=?',(sale['sale'],))['snapshot'],before)
  self.assertEqual(self.k.invoice_status(A,'BPR',sale['sale'])['due'],400)
 def test_receipt_snapshot(self):
  result=self.pay(self.sale());self.assertEqual(result['receipt']['amount'],200);self.assertEqual(result['receipt']['due'],400)
 def test_replay_one_receipt(self):
  sale=self.sale();self.assertEqual(self.pay(sale),self.pay(sale));self.assertEqual(len(self.k.rows('SELECT * FROM payment_receipts')),1)
 def test_replay_changed_amount(self):
  sale=self.sale();self.pay(sale)
  with self.assertRaisesRegex(RuleError,'IDEMPOTENCY'):self.pay(sale,amount=100)
 def test_overpayment_atomic(self):
  sale=self.sale()
  with self.assertRaisesRegex(RuleError,'OVERPAYMENT'):self.pay(sale,amount=601)
  self.assertEqual(self.k.rows('SELECT * FROM payment_receipts'),[]);self.assertEqual(self.k.statement(A,'BPR','c')['closing'],600)
 def test_settle_exact_balance(self):
  sale=self.sale();self.pay(sale,amount=600);self.assertEqual(self.k.invoice_status(A,'BPR',sale['sale'])['due'],0)
 def test_settlement_updates_cash(self):
  sale=self.sale();self.pay(sale,method='MOBILE_MONEY');self.assertEqual(self.k.cash_expected(A,'BPR',self.sid),{'CASH':5400,'MOBILE_MONEY':200,'CARD':0})
 def test_no_session_no_settlement(self):
  sale=self.sale();self.k.close_cash(A,'BPR','close',self.sid,{'CASH':5400,'MOBILE_MONEY':0,'CARD':0},'Clôture')
  with self.assertRaisesRegex(RuleError,'CASH_SESSION_REQUIRED'):self.pay(sale)
 def test_cross_store_customer_denied(self):
  with self.assertRaisesRegex(RuleError,'CUSTOMER_UNKNOWN_OR_FORBIDDEN'):self.k.statement(replace(A,stores=frozenset(['BPR','OTHER'])),'OTHER','c')
 def test_read_permission(self):
  with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.statement(replace(A,permissions=P-{'accounts.read'}),'BPR','c')
 def test_draft_restores_customer(self):
  self.k.save_cart(A,'BPR','draft',[{'supply':'s','qty':1000,'price':1000}],'c');self.k.close();self.k=AccountKernel(self.path)
  self.assertEqual(self.k.resume_cart(A,'BPR','draft')['customer'],'c')
 def test_sale_consumes_draft_context(self):
  self.k.save_cart(A,'BPR','sale',[{'supply':'s','qty':1000,'price':1000}],'c');self.sale()
  self.assertEqual(self.k.rows('SELECT * FROM draft_context'),[]);self.assertEqual(self.k.rows('SELECT * FROM drafts'),[])
 def test_receipt_immutable(self):
  self.pay(self.sale())
  with self.assertRaises(sqlite3.IntegrityError):self.k.db.execute("UPDATE payment_receipts SET snapshot='{}'")
 def test_customer_scope_immutable(self):
  with self.assertRaises(sqlite3.IntegrityError):self.k.db.execute("DELETE FROM customer_stores")
 def test_schema_migration_preserves_data(self):
  from cash_kernel import CashKernel
  legacy=str(Path(self.tmp.name)/'legacy.db');old=CashKernel(legacy)
  old.add_customer(A,'BPR','legacy-c','legacy-c','Client historique',3000)
  old.close();upgraded=AccountKernel(legacy)
  try:
   self.assertEqual(upgraded.statement(A,'BPR','legacy-c')['closing'],0)
   self.assertEqual(upgraded.customer('legacy-c','BPR')['name'],'Client historique')
  finally:upgraded.close()
 def test_receipt_failure_rolls_back_everything(self):
  sale=self.sale();self.k.db.execute("CREATE TRIGGER fail_receipt BEFORE INSERT ON payment_receipts BEGIN SELECT RAISE(ABORT,'INJECTED'); END;")
  with self.assertRaises(sqlite3.IntegrityError):self.pay(sale)
  self.assertEqual(self.k.statement(A,'BPR','c')['closing'],600);self.assertEqual(self.k.cash_expected(A,'BPR',self.sid)['CASH'],5400)
  self.assertIsNone(self.k.one('SELECT id FROM operations WHERE id=?',('pay',)))
