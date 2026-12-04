import unittest,json
from test_inventory import InventoryTests as Fixtures,A
from kernel import RuleError
class InventoryReviewTests(unittest.TestCase):
 setUp=Fixtures.setUp
 tearDown=Fixtures.tearDown
 start=Fixtures.start
 inv=Fixtures.inv
 save=Fixtures.save
 complete=Fixtures.complete
 finish=Fixtures.finish
 def review(self):return self.k.inventory_review(A,'S','i')
 def test_missing_lines(self):self.start();r=self.review()['review'];self.assertEqual(2,r['missing']);self.assertFalse(r['ready'])
 def test_complete_ready(self):self.complete();r=self.review()['review'];self.assertTrue(r['ready']);self.assertEqual(2,r['changed'])
 def test_unchanged(self):self.start();self.save(qty=8000);self.save('t',8000);self.assertEqual(2,self.review()['review']['unchanged'])
 def test_conflict_identified_by_line(self):
  self.complete();self.k.quarantine_stock(A,'S','h','s',1000,False,'Controle');r=self.review();self.assertEqual(1,r['review']['conflicts']);self.assertTrue(r['lines'][0]['stockChanged']);self.assertFalse(r['lines'][1]['stockChanged'])
 def test_round_trip_flagged(self):
  self.complete();self.k.quarantine_stock(A,'S','h','s',1000,False,'Controle');self.k.quarantine_stock(A,'S','l','s',1000,True,'Controle');self.assertEqual(1,self.review()['review']['conflicts'])
 def test_preview_no_writes(self):
  self.complete();before=list(self.k.db.iterdump());self.review();self.assertEqual(before,list(self.k.db.iterdump()))
 def test_refresh_removes_conflict_but_requires_count(self):
  self.complete();self.k.quarantine_stock(A,'S','h','s',1000,False,'Controle');self.k.refresh_line(A,'S','f','i',2,'s');r=self.review()['review'];self.assertEqual(0,r['conflicts']);self.assertEqual(1,r['missing']);self.assertFalse(r['ready'])
 def test_closed_not_ready(self):self.complete();self.finish();self.assertFalse(self.review()['review']['ready'])
 def test_difference_signed(self):self.complete();self.assertEqual([-2000,1000],[x['difference'] for x in self.review()['lines']])
 def test_preview_does_not_replace_validation(self):
  self.complete();self.assertTrue(self.review()['review']['ready']);self.k.quarantine_stock(A,'S','h','s',1000,False,'Controle')
  with self.assertRaisesRegex(RuleError,'STOCK_CHANGED'):self.finish()
 def test_unrecorded_count_has_no_difference(self):self.start();self.assertIsNone(self.review()['lines'][0]['difference'])
 def test_expired_surplus_blocked(self):
  self.k.supply(A,'S','sx','x','lot','p','F','FACx','1','boite',1000,'2026-11-19');self.k.receive(A,'S','rx','x',1000,1000,0,0,'Controle');self.k.start_inventory(A,'S','start','i','Inventaire',['x']);self.save('x',2000);r=self.review()['review'];self.assertEqual(1,r['expiredSurplus']);self.assertFalse(r['ready'])
# Avoid collecting the imported fixture TestCase a second time.
del Fixtures
if __name__=='__main__':unittest.main()
