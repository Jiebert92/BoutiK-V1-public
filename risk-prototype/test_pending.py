import unittest,tempfile,json
from pathlib import Path
from datetime import date
from dataclasses import replace
from kernel import Kernel,Actor,RuleError
A=Actor('owner','OWNER','device',frozenset(['S','OTHER']),frozenset(['catalog.write','buy.write','receive.validate']))
class PendingTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.path=str(Path(self.tmp.name)/'db');self.k=Kernel(self.path,today=lambda:date(2026,11,20))
  self.k.add_product(A,'S','p','p','Produit','u',100)
  self.k.supply(A,'S','s','s','lot','p','F','FAC','10','boite',10000)
  self.k.receive(A,'S','r','s',10000,2000,0,8000,'Controle')
 def tearDown(self):self.k.close();self.tmp.cleanup()
 def resolve(self,accepted=3000,refused=1000,op='d',**kw):return self.k.resolve_pending(A,'S',op,'s',accepted,refused,'Decision',**kw)
 def test_partial(self):
  self.resolve();self.assertEqual(5000,self.k.stock('s'));self.assertEqual(4000,self.k.stock('s','TO_DECIDE'))
 def test_all_refused(self):
  self.resolve(0,8000);self.assertEqual(2000,self.k.stock('s'));self.assertEqual(0,self.k.stock('s','TO_DECIDE'))
 def test_all_accepted(self):
  self.resolve(8000,0);self.assertEqual(10000,self.k.stock('s'))
 def test_replay(self):
  first=self.resolve();self.assertEqual(first,self.resolve());self.assertEqual(5000,self.k.stock('s'))
 def test_conflicting_replay(self):
  self.resolve()
  with self.assertRaisesRegex(RuleError,'IDEMPOTENCY'):self.resolve(2000,1000)
 def test_overflow_pending(self):
  with self.assertRaisesRegex(RuleError,'PENDING_QUANTITY'):self.resolve(9000,0)
  self.assertEqual(8000,self.k.stock('s','TO_DECIDE'))
 def test_zero(self):
  with self.assertRaises(RuleError):self.resolve(0,0)
 def test_negative(self):
  with self.assertRaises(RuleError):self.resolve(-1,1)
 def test_reason_required(self):
  with self.assertRaises(RuleError):self.k.resolve_pending(A,'S','d','s',1000,0,'')
 def test_permission(self):
  with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.resolve_pending(replace(A,permissions=frozenset()),'S','d','s',1000,0,'Test')
 def test_store_scope(self):
  with self.assertRaisesRegex(RuleError,'STORE'):self.k.resolve_pending(A,'OTHER','d','s',1000,0,'Test')
 def test_rollback(self):
  with self.assertRaisesRegex(RuleError,'TEST_FAILURE'):self.resolve(fail_after_debit=True)
  self.assertEqual(8000,self.k.stock('s','TO_DECIDE'));self.assertEqual(2000,self.k.stock('s'))
 def test_audit_and_no_new_receipt(self):
  self.resolve();row=self.k.one("SELECT * FROM audit WHERE event='PENDING_RESOLVED'")
  self.assertEqual(1000,json.loads(row['after_state'])['refused']);self.assertEqual(1,self.k.one('SELECT COUNT(*) n FROM receipts')['n'])
 def test_reopen(self):
  self.resolve();self.k.close();self.k=Kernel(self.path);self.assertEqual(4000,self.k.stock('s','TO_DECIDE'))
 def test_expired_acceptance_denied(self):
  self.k.today=lambda:date(2027,1,1)
  self.k.supply(A,'S','sx','sx','lot','p','F','FAC2','1','boite',1000,'2026-11-19')
  self.k.receive(A,'S','rx','sx',1000,0,0,1000,'Controle')
  with self.assertRaisesRegex(RuleError,'EXPIRED'):self.k.resolve_pending(A,'S','dx','sx',1000,0,'Controle')
 def test_expired_refusal_allowed(self):
  self.k.supply(A,'S','sx','sx','lot','p','F','FAC2','1','boite',1000,'2026-11-19')
  self.k.receive(A,'S','rx','sx',1000,0,0,1000,'Controle')
  self.k.resolve_pending(A,'S','dx','sx',0,1000,'Refus expiration');self.assertEqual(0,self.k.stock('sx','TO_DECIDE'))
if __name__=='__main__':unittest.main()
