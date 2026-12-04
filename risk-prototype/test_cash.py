import unittest,tempfile,sqlite3,json
from pathlib import Path
from dataclasses import replace
from kernel import Actor,RuleError
from cash_kernel import CashKernel
P=frozenset(['catalog.write','customers.write','buy.write','receive.validate','sale.validate','credit.allow','payment.receive','sale.draft','cash.open','cash.use','cash.read','cash.close'])
A=Actor('owner','OWNER','A',frozenset(['BPR']),P)
class CashTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.path=str(Path(self.tmp.name)/'cash.db');self.k=CashKernel(self.path)
  self.k.add_product(A,'BPR','p','p','Article test','unité',1000);self.k.supply(A,'BPR','s','s','l','p','f','F','10','pièces',10000);self.k.receive(A,'BPR','r','s',10000,10000,0,0,'Reçu')
 def tearDown(self):self.k.close();self.tmp.cleanup()
 def open(self):return self.k.open_cash(A,'BPR','open',5000)['session']
 def sale(self,op='sale',payments=None,**kw):return self.k.sale(A,'BPR',op,[{'supply':'s','qty':1000,'price':1000}],payments if payments is not None else [{'method':'CASH','amount':1000}],**kw)
 def test_no_session_no_sale(self):
  with self.assertRaisesRegex(RuleError,'CASH_SESSION_REQUIRED'):self.sale()
  self.assertEqual(self.k.stock('s'),10000)
 def test_open_idempotent(self):self.assertEqual(self.open(),self.open());self.assertEqual(len(self.k.rows('SELECT * FROM cash_sessions')),1)
 def test_second_open_denied(self):
  self.open()
  with self.assertRaisesRegex(RuleError,'ALREADY_OPEN'):self.k.open_cash(A,'BPR','other',100)
 def test_cash_sale(self):
  sid=self.open();self.sale();self.assertEqual(self.k.cash_expected(A,'BPR',sid),{'CASH':6000,'MOBILE_MONEY':0,'CARD':0})
 def test_mixed_sale(self):
  sid=self.open();self.sale(payments=[{'method':'CASH','amount':400},{'method':'MOBILE_MONEY','amount':600}]);self.assertEqual(self.k.cash_expected(A,'BPR',sid),{'CASH':5400,'MOBILE_MONEY':600,'CARD':0})
 def test_replay_does_not_double_cash(self):
  sid=self.open();self.sale();self.sale();self.assertEqual(self.k.cash_expected(A,'BPR',sid)['CASH'],6000)
 def test_close_equal(self):
  sid=self.open();self.sale();r=self.k.close_cash(A,'BPR','close',sid,{'CASH':6000,'MOBILE_MONEY':0,'CARD':0});self.assertFalse(r['alert_required']);self.assertIsNone(self.k.active_cash(A,'BPR'))
 def test_difference_requires_reason(self):
  sid=self.open()
  with self.assertRaisesRegex(RuleError,'INVALID_TEXT'):self.k.close_cash(A,'BPR','close',sid,{'CASH':4900,'MOBILE_MONEY':0,'CARD':0})
  self.assertIsNotNone(self.k.active_cash(A,'BPR'))
 def test_difference_preserved(self):
  sid=self.open();r=self.k.close_cash(A,'BPR','close',sid,{'CASH':4900,'MOBILE_MONEY':0,'CARD':0},'Manquant constaté');self.assertEqual(r['differences']['CASH'],-100);self.assertTrue(r['alert_required'])
 def test_close_idempotent(self):
  sid=self.open();c={'CASH':5000,'MOBILE_MONEY':0,'CARD':0};self.assertEqual(self.k.close_cash(A,'BPR','close',sid,c),self.k.close_cash(A,'BPR','close',sid,c))
 def test_sale_after_close_denied(self):
  sid=self.open();self.k.close_cash(A,'BPR','close',sid,{'CASH':5000,'MOBILE_MONEY':0,'CARD':0})
  with self.assertRaisesRegex(RuleError,'SESSION_REQUIRED'):self.sale()
 def test_replay_sale_after_close_returns_original(self):
  sid=self.open();s=self.sale();self.k.close_cash(A,'BPR','close',sid,{'CASH':6000,'MOBILE_MONEY':0,'CARD':0});self.assertEqual(s,self.sale())
 def test_other_device_cannot_use_session(self):
  self.open();b=replace(A,device='B')
  with self.assertRaisesRegex(RuleError,'SESSION_REQUIRED'):self.k.sale(b,'BPR','sale',[{'supply':'s','qty':1000,'price':1000}],[{'method':'CASH','amount':1000}])
 def test_cash_read_scope(self):
  sid=self.open()
  with self.assertRaisesRegex(RuleError,'SCOPE'):self.k.cash_expected(replace(A,id='other'),'BPR',sid)
 def test_missing_count_method(self):
  sid=self.open()
  with self.assertRaisesRegex(RuleError,'COUNT_ALL'):self.k.close_cash(A,'BPR','close',sid,{'CASH':5000})
 def test_rollback_cash(self):
  sid=self.open()
  with self.assertRaises(RuntimeError):self.sale(fail_at='after_stock')
  self.assertEqual(self.k.cash_expected(A,'BPR',sid)['CASH'],5000);self.assertEqual(len(self.k.rows('SELECT * FROM cash_entries')),0)
 def test_reopen_persists_session(self):
  sid=self.open();self.sale();self.k.close();self.k=CashKernel(self.path);self.assertEqual(self.k.active_cash(A,'BPR')['id'],sid);self.assertEqual(self.k.cash_expected(A,'BPR',sid)['CASH'],6000)
 def test_closure_immutable(self):
  sid=self.open();self.k.close_cash(A,'BPR','close',sid,{'CASH':5000,'MOBILE_MONEY':0,'CARD':0})
  with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE'):self.k.db.execute('DELETE FROM cash_closures')
 def test_new_session_after_close(self):
  sid=self.open();self.k.close_cash(A,'BPR','close',sid,{'CASH':5000,'MOBILE_MONEY':0,'CARD':0});new=self.k.open_cash(A,'BPR','open2',1000)['session'];self.assertNotEqual(sid,new)
 def test_cash_permission(self):
  with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.open_cash(replace(A,permissions=P-{'cash.open'}),'BPR','open',0)
 def test_settlement_in_current_session(self):
  sid=self.open();self.k.add_customer(A,'BPR','c','c','Client test',10000);s=self.sale(payments=[],customer='c');self.k.settle(A,'BPR','pay',s['sale'],'CARD',1000,'Solde');self.assertEqual(self.k.cash_expected(A,'BPR',sid)['CARD'],1000)
 def test_negative_opening(self):
  with self.assertRaisesRegex(RuleError,'INVALID_INTEGER'):self.k.open_cash(A,'BPR','open',-1)
if __name__=='__main__':unittest.main(verbosity=2)
