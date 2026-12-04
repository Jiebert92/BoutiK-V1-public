import unittest,tempfile,json
from pathlib import Path
from datetime import date
from dataclasses import replace
from kernel import Kernel,Actor,RuleError
A=Actor('owner','OWNER','device',frozenset(['S','OTHER']),frozenset(['catalog.write','buy.write','receive.validate','stock.count']))
class CountTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.path=str(Path(self.tmp.name)/'db');self.k=Kernel(self.path,today=lambda:date(2026,11,20))
  self.k.add_product(A,'S','p','p','Produit','u',100)
  self.k.supply(A,'S','s','s','lot','p','F','FAC','10','boite',10000)
  self.k.receive(A,'S','r','s',10000,8000,0,2000,'Controle')
 def tearDown(self):self.k.close();self.tmp.cleanup()
 def count(self,counted=6000,op='c',expected=8000,**kw):return self.k.count_stock(A,'S',op,'s',expected,counted,'Comptage',**kw)
 def test_shortage(self):self.assertEqual(-2000,self.count()['difference']);self.assertEqual(6000,self.k.stock('s'))
 def test_surplus(self):self.count(9000);self.assertEqual(9000,self.k.stock('s'))
 def test_zero(self):self.count(0);self.assertEqual(0,self.k.stock('s'))
 def test_unchanged(self):
  n=len(self.k.rows('SELECT * FROM movements'));self.count(8000);self.assertEqual(n,len(self.k.rows('SELECT * FROM movements')))
 def test_pending_untouched(self):self.count();self.assertEqual(2000,self.k.stock('s','TO_DECIDE'))
 def test_replay(self):first=self.count();self.assertEqual(first,self.count());self.assertEqual(6000,self.k.stock('s'))
 def test_conflict(self):
  self.count()
  with self.assertRaisesRegex(RuleError,'IDEMPOTENCY'):self.count(5000)
 def test_stale(self):
  self.k.resolve_pending(A,'S','d','s',1000,0,'Decision')
  with self.assertRaisesRegex(RuleError,'RECOUNT'):self.count()
  self.assertEqual(9000,self.k.stock('s'))
 def test_permission(self):
  with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.count_stock(replace(A,permissions=frozenset()),'S','c','s',8000,6000,'Test')
 def test_store(self):
  with self.assertRaisesRegex(RuleError,'STORE'):self.k.count_stock(A,'OTHER','c','s',8000,6000,'Test')
 def test_negative(self):
  with self.assertRaises(RuleError):self.count(-1)
 def test_reason(self):
  with self.assertRaises(RuleError):self.k.count_stock(A,'S','c','s',8000,6000,'')
 def test_rollback(self):
  with self.assertRaisesRegex(RuleError,'TEST_FAILURE'):self.count(fail_after_move=True)
  self.assertEqual(8000,self.k.stock('s'))
 def test_reopen(self):
  self.count();self.k.close();self.k=Kernel(self.path);self.assertEqual(6000,self.k.stock('s'))
 def test_audit(self):
  self.count();a=self.k.one("SELECT * FROM audit WHERE event='STOCK_COUNT_VALIDATED'")
  self.assertEqual(8000,json.loads(a['before_state'])['available']);self.assertEqual(6000,json.loads(a['after_state'])['counted'])
if __name__=='__main__':unittest.main()
