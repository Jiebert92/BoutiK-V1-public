import unittest,tempfile,json
from pathlib import Path
from datetime import date
from dataclasses import replace
from kernel import Kernel,Actor,RuleError
A=Actor('owner','OWNER','device',frozenset(['S','OTHER']),frozenset(['catalog.write','buy.write','receive.validate','stock.hold','stock.release','sale.validate']))
class QuarantineTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.path=str(Path(self.tmp.name)/'db');self.k=Kernel(self.path,today=lambda:date(2026,11,20))
  self.k.add_product(A,'S','p','p','Produit','u',100)
  self.k.supply(A,'S','s','s','lot','p','F','FAC','10','boite',10000)
  self.k.receive(A,'S','r','s',10000,8000,0,2000,'Controle')
 def tearDown(self):self.k.close();self.tmp.cleanup()
 def hold(self,q=3000,op='h',**kw):return self.k.quarantine_stock(A,'S',op,'s',q,False,'Controle',**kw)
 def release(self,q=1000,op='l'):return self.k.quarantine_stock(A,'S',op,'s',q,True,'Controle termine')
 def test_hold(self):self.hold();self.assertEqual(5000,self.k.stock('s'));self.assertEqual(3000,self.k.stock('s','QUARANTINE'))
 def test_release_partial(self):self.hold();self.release();self.assertEqual(6000,self.k.stock('s'));self.assertEqual(2000,self.k.stock('s','QUARANTINE'))
 def test_conservation(self):self.hold();self.release();self.assertEqual(10000,sum(self.k.stock('s',b) for b in ['AVAILABLE','TO_DECIDE','QUARANTINE']))
 def test_pending_untouched(self):self.hold();self.assertEqual(2000,self.k.stock('s','TO_DECIDE'))
 def test_replay(self):a=self.hold();self.assertEqual(a,self.hold());self.assertEqual(5000,self.k.stock('s'))
 def test_conflict(self):
  self.hold()
  with self.assertRaisesRegex(RuleError,'IDEMPOTENCY'):self.hold(2000)
 def test_over_hold(self):
  with self.assertRaisesRegex(RuleError,'SOURCE_STOCK'):self.hold(9000)
 def test_over_release(self):
  self.hold()
  with self.assertRaisesRegex(RuleError,'SOURCE_STOCK'):self.release(4000)
 def test_permission_hold(self):
  with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.quarantine_stock(replace(A,permissions=frozenset(['stock.release'])),'S','h','s',1000,False,'Test')
 def test_permission_release(self):
  self.hold()
  with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.quarantine_stock(replace(A,permissions=frozenset(['stock.hold'])),'S','l','s',1000,True,'Test')
 def test_scope(self):
  with self.assertRaisesRegex(RuleError,'STORE'):self.k.quarantine_stock(A,'OTHER','h','s',1000,False,'Test')
 def test_zero(self):
  with self.assertRaises(RuleError):self.hold(0)
 def test_reason(self):
  with self.assertRaises(RuleError):self.k.quarantine_stock(A,'S','h','s',1000,False,'')
 def test_rollback(self):
  with self.assertRaisesRegex(RuleError,'TEST_FAILURE'):self.hold(fail_after_debit=True)
  self.assertEqual(8000,self.k.stock('s'));self.assertEqual(0,self.k.stock('s','QUARANTINE'))
 def test_reopen(self):
  self.hold();self.k.close();self.k=Kernel(self.path);self.assertEqual(3000,self.k.stock('s','QUARANTINE'))
 def test_audit(self):
  self.hold();self.release();self.assertEqual(2,self.k.one("SELECT COUNT(*) n FROM audit WHERE event IN ('STOCK_QUARANTINED','QUARANTINE_RELEASED')")['n'])
 def test_sale_cannot_consume_quarantine(self):
  self.hold(8000)
  with self.assertRaisesRegex(RuleError,'INSUFFICIENT_AVAILABLE'):self.k.sale(A,'S','sale',[{'supply':'s','qty':1000,'price':100}],[{'method':'CASH','amount':100}])
 def test_expired_can_be_isolated_not_released(self):
  self.k.supply(A,'S','sx','sx','lot','p','F','FAC2','1','boite',1000,'2026-11-19')
  self.k.receive(A,'S','rx','sx',1000,1000,0,0,'Controle')
  self.k.quarantine_stock(A,'S','hx','sx',1000,False,'Expiration')
  with self.assertRaisesRegex(RuleError,'EXPIRED'):self.k.quarantine_stock(A,'S','lx','sx',1000,True,'Controle')
if __name__=='__main__':unittest.main()
