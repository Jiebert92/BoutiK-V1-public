import unittest,tempfile,sqlite3,json
from pathlib import Path
from datetime import date
from dataclasses import replace
from kernel import Actor,RuleError
from inventory_kernel import InventoryKernel
A=Actor('owner','OWNER','device',frozenset(['S','OTHER']),frozenset(['catalog.write','buy.write','receive.validate','stock.count','stock.hold','stock.release']))
class InventoryTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.path=str(Path(self.tmp.name)/'db');self.k=InventoryKernel(self.path,today=lambda:date(2026,11,20))
  self.k.add_product(A,'S','p','p','Produit','u',100)
  for sid in ['s','t']:
   self.k.supply(A,'S','s'+sid,sid,'lot','p','F','FAC'+sid,'10','boite',10000)
   self.k.receive(A,'S','r'+sid,sid,10000,8000,0,2000,'Controle')
 def tearDown(self):self.k.close();self.tmp.cleanup()
 def start(self):return self.k.start_inventory(A,'S','start','i','Inventaire',['s','t'])
 def inv(self):return self.k.inventory(A,'S','i')
 def save(self,sid='s',qty=6000,op=None):return self.k.save_line(A,'S',op or 'save'+sid,'i',self.inv()['revision'],sid,qty,'Compte')
 def complete(self):self.start();self.save();self.save('t',9000)
 def finish(self,cancel=False,op='finish',**kw):return self.k.finish_inventory(A,'S',op,'i',self.inv()['revision'],cancel,'Cloture',**kw)
 def test_start_does_not_change_stock(self):self.start();self.assertEqual(8000,self.k.stock('s'));self.assertIsNone(self.inv()['lines'][0]['counted'])
 def test_save_does_not_change_stock(self):self.start();self.save();self.assertEqual(8000,self.k.stock('s'));self.assertEqual(6000,self.inv()['lines'][0]['counted'])
 def test_atomic_finish(self):self.complete();self.finish();self.assertEqual(6000,self.k.stock('s'));self.assertEqual(9000,self.k.stock('t'));self.assertEqual('VALIDATED',self.inv()['status'])
 def test_pending_untouched(self):self.complete();self.finish();self.assertEqual(2000,self.k.stock('s','TO_DECIDE'))
 def test_incomplete(self):
  self.start();self.save()
  with self.assertRaisesRegex(RuleError,'INCOMPLETE'):self.finish()
  self.assertEqual(8000,self.k.stock('s'))
 def test_reopen_draft(self):
  self.start();self.save();self.k.close();self.k=InventoryKernel(self.path);self.assertEqual(6000,self.inv()['lines'][0]['counted'])
 def test_stale_draft(self):
  self.start();self.save()
  with self.assertRaisesRegex(RuleError,'DRAFT_CHANGED'):self.k.save_line(A,'S','old','i',0,'t',7000,'Compte')
 def test_stale_stock(self):
  self.complete();self.k.quarantine_stock(A,'S','h','s',1000,False,'Controle')
  with self.assertRaisesRegex(RuleError,'STOCK_CHANGED'):self.finish()
  self.assertEqual(8000,self.k.stock('t'))
 def test_round_trip_detected(self):
  self.complete();self.k.quarantine_stock(A,'S','h','s',1000,False,'Controle');self.k.quarantine_stock(A,'S','l','s',1000,True,'Controle')
  self.assertEqual(8000,self.k.stock('s'))
  with self.assertRaisesRegex(RuleError,'STOCK_CHANGED'):self.finish()
 def test_refresh_requires_recount(self):
  self.complete();self.k.refresh_line(A,'S','refresh','i',self.inv()['revision'],'s')
  self.assertIsNone(self.inv()['lines'][0]['counted'])
  with self.assertRaisesRegex(RuleError,'INCOMPLETE'):self.finish()
 def test_refresh_and_recount(self):
  self.complete();self.k.quarantine_stock(A,'S','h','s',1000,False,'Controle');self.k.refresh_line(A,'S','refresh','i',self.inv()['revision'],'s');self.save(qty=6500,op='recount');self.finish();self.assertEqual(6500,self.k.stock('s'));self.assertEqual(1000,self.k.stock('s','QUARANTINE'))
 def test_cancel_no_movements(self):self.start();self.save();self.finish(True);self.assertEqual(8000,self.k.stock('s'));self.assertEqual('CANCELLED',self.inv()['status'])
 def test_closed_not_editable(self):
  self.complete();self.finish()
  with self.assertRaisesRegex(RuleError,'CLOSED'):self.save(op='newsave')
 def test_closed_db_immutable(self):
  self.complete();self.finish()
  with self.assertRaises(sqlite3.IntegrityError):self.k.db.execute("UPDATE inventory_sessions SET title='Change' WHERE id='i'")
 def test_no_delete(self):
  self.start()
  with self.assertRaises(sqlite3.IntegrityError):self.k.db.execute("DELETE FROM inventory_sessions WHERE id='i'")
 def test_replay_finish(self):
  self.complete();rev=self.inv()['revision'];a=self.k.finish_inventory(A,'S','finish','i',rev,False,'Cloture');b=self.k.finish_inventory(A,'S','finish','i',rev,False,'Cloture');self.assertEqual(a,b);self.assertEqual(6000,self.k.stock('s'))
 def test_replay_save(self):
  self.start();self.k.save_line(A,'S','save','i',0,'s',6000,'Compte');self.k.save_line(A,'S','save','i',0,'s',6000,'Compte');self.assertEqual(1,self.inv()['revision'])
 def test_rollback_all(self):
  self.complete()
  with self.assertRaisesRegex(RuleError,'TEST_FAILURE'):self.finish(fail_after_move=True)
  self.assertEqual(8000,self.k.stock('s'));self.assertEqual(8000,self.k.stock('t'));self.assertEqual('DRAFT',self.inv()['status'])
 def test_owner_scope(self):
  self.start()
  with self.assertRaisesRegex(RuleError,'FORBIDDEN'):self.k.inventory(replace(A,id='other'),'S','i')
 def test_store_scope(self):
  self.start()
  with self.assertRaisesRegex(RuleError,'FORBIDDEN'):self.k.inventory(A,'OTHER','i')
 def test_permission(self):
  with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.start_inventory(replace(A,permissions=frozenset()),'S','start','i','Inventaire',['s'])
 def test_duplicate_scope(self):
  with self.assertRaisesRegex(RuleError,'SCOPE'):self.k.start_inventory(A,'S','start','i','Inventaire',['s','s'])
 def test_empty_scope(self):
  with self.assertRaisesRegex(RuleError,'SCOPE'):self.k.start_inventory(A,'S','start','i','Inventaire',[])
 def test_zero_is_valid_count(self):self.start();self.save(qty=0);self.save('t',0);self.finish();self.assertEqual(0,self.k.stock('s'))
 def test_schema_additive(self):
  before=self.k.one('SELECT COUNT(*) n FROM movements')['n'];self.k.db.executescript(Path(__file__).with_name('inventory_schema.sql').read_text());self.assertEqual(before,self.k.one('SELECT COUNT(*) n FROM movements')['n'])
 def test_negative_count(self):
  self.start()
  with self.assertRaises(RuleError):self.save(qty=-1)
 def test_no_adjustment_when_all_equal(self):
  self.start();self.save(qty=8000);self.save('t',8000);n=self.k.one('SELECT COUNT(*) n FROM movements')['n'];self.finish();self.assertEqual(n,self.k.one('SELECT COUNT(*) n FROM movements')['n'])
 def test_other_supply_movement_does_not_conflict(self):
  self.k.start_inventory(A,'S','start','i','Inventaire',['s']);self.save();self.k.quarantine_stock(A,'S','h','t',1000,False,'Controle');self.finish();self.assertEqual(6000,self.k.stock('s'))
 def test_unknown_line(self):
  self.start()
  with self.assertRaisesRegex(RuleError,'LINE_UNKNOWN'):self.save('unknown')
 def test_too_large_scope(self):
  with self.assertRaisesRegex(RuleError,'SCOPE'):self.k.start_inventory(A,'S','start','i','Inventaire',[str(i) for i in range(101)])
 def test_expired_surplus_rejected(self):
  self.k.supply(A,'S','sx','x','lot','p','F','FACx','1','boite',1000,'2026-11-19')
  self.k.receive(A,'S','rx','x',1000,1000,0,0,'Controle')
  self.k.start_inventory(A,'S','start','i','Inventaire',['x']);self.save('x',2000)
  with self.assertRaisesRegex(RuleError,'EXPIRED'):self.finish()
if __name__=='__main__':unittest.main()
