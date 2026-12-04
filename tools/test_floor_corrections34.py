from pathlib import Path
import unittest,sqlite3,json,re,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[1];A=ROOT/'android-client/app/src/main/assets';K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
OLD=['schema','cash_schema','accounts_schema','inventory_schema','catalog_schema','cost_schema','stock_schema','commercial_schema','sector_schema','alert_schema','floor_schema','mode_schema','order_schema','photo_schema','reference_schema','units_schema','category_thumb_schema','international_schema','floor_zones_schema']
def old_database():
 db=sqlite3.connect(':memory:');db.execute('PRAGMA foreign_keys=ON')
 for name in OLD:db.executescript((A/(name+'.sql')).read_text())
 return db

def migrate(db):
 db.commit();db.execute('BEGIN');db.execute('PRAGMA defer_foreign_keys=ON')
 try:
  for line in (A/'floor_service_schema.sql').read_text().splitlines():
   if line and not line.startswith(('--','PRAGMA')):db.execute(line)
  if db.execute('PRAGMA foreign_key_check').fetchall():raise RuntimeError('DATABASE_FOREIGN_KEY_FAILED')
  db.execute('PRAGMA defer_foreign_keys=OFF');db.commit()
 except Exception:db.rollback();raise

class FloorCorrections34(unittest.TestCase):
 def setUp(self):self.db=old_database()
 def tearDown(self):self.db.close()
 def session(self,id='s1',store='shop',table='t1',people=1):self.db.execute('INSERT INTO sector_sessions VALUES(?,?,?,?,?,?,?,?,?,?)',(id,store,table,people,'user','OPEN',0,'at',None,'{"floor":true}'))
 def group(self,id='g',store='shop'):self.db.execute('INSERT INTO sector_groups VALUES(?,?,?,?,?,?,?,?)',(id,store,'Groupe',0,'OPEN','at',None,'{"mode":"TABLES"}'))
 def sale(self):
  self.db.execute("INSERT INTO operations VALUES('op','shop','user','device','fp','{}','at')")
  self.db.execute("INSERT INTO sales VALUES('sale','op','shop',NULL,100)")
  self.db.execute("INSERT INTO invoices VALUES('invoice','sale','{}')")
 def test_actual_production_java_service_policy(self):
  with tempfile.TemporaryDirectory() as d:
   build=subprocess.run(['javac','--release','17','-d',d,str(K/'FloorServicePolicy.java'),str(ROOT/'tests-jvm/FloorServicePolicyChecks.java')],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',d,'FloorServicePolicyChecks'],capture_output=True,text=True,timeout=20)
   self.assertEqual(0,run.returncode,run.stdout+run.stderr);print(run.stdout.strip())
 def test_fresh_migration_allows_empty_session(self):
  migrate(self.db);self.session(people=0);self.assertEqual(0,self.db.execute('SELECT people FROM sector_sessions').fetchone()[0])
 def test_populated_migration_preserves_sessions_seats_groups_and_invoice_links(self):
  self.session();self.session('s2',table='t2');self.sale();self.group()
  self.db.execute("INSERT INTO sector_seats VALUES('s1','A1','SEATED','at',NULL,NULL,NULL,NULL,0,'{}')")
  self.db.execute("INSERT INTO sector_group_seats VALUES('g','s1','A1')")
  self.db.execute("INSERT INTO sector_session_sales VALUES('s1','sale','Payer','[]')")
  migrate(self.db)
  self.assertEqual(2,self.db.execute('SELECT COUNT(*) FROM sector_sessions').fetchone()[0]);self.assertEqual(1,self.db.execute('SELECT COUNT(*) FROM sector_seats').fetchone()[0]);self.assertEqual(1,self.db.execute('SELECT COUNT(*) FROM sector_group_seats').fetchone()[0])
  self.assertEqual(('s1','sale','Payer','[]'),self.db.execute('SELECT * FROM sector_session_sales').fetchone());self.assertEqual([],self.db.execute('PRAGMA foreign_key_check').fetchall())
 def test_one_sale_can_link_two_sessions_but_not_twice_same_pair(self):
  self.session();self.session('s2',table='t2');self.sale();migrate(self.db)
  self.db.execute("INSERT INTO sector_session_sales VALUES('s1','sale','P','[\"o1\"]')");self.db.execute("INSERT INTO sector_session_sales VALUES('s2','sale','P','[\"o2\"]')")
  self.assertEqual(1,self.db.execute('SELECT COUNT(DISTINCT sale) FROM sector_session_sales').fetchone()[0])
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO sector_session_sales VALUES('s2','sale','P','[]')")
 def test_invoice_links_still_immutable(self):
  self.session();self.sale();migrate(self.db);self.db.execute("INSERT INTO sector_session_sales VALUES('s1','sale','P','[]')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE sector_session_sales SET payer='other'")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('DELETE FROM sector_session_sales')
 def test_migration_preserves_session_revision_trigger(self):
  self.session();migrate(self.db)
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE sector_sessions SET people=2 WHERE id='s1'")
  self.db.execute("UPDATE sector_sessions SET people=2,revision=revision+1 WHERE id='s1'")
 def test_group_scope_rejects_other_store(self):
  self.session(store='other');self.group();migrate(self.db)
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO floor_group_tables VALUES('g','s1','t1')")
 def test_session_can_belong_only_one_table_group(self):
  self.session();self.group();self.group('g2');migrate(self.db);self.db.execute("INSERT INTO floor_group_tables VALUES('g','s1','t1')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO floor_group_tables VALUES('g2','s1','t1')")
 def test_group_scope_rejects_wrong_table_and_closed_session(self):
  self.session();self.group();migrate(self.db)
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO floor_group_tables VALUES('g','s1','wrong')")
  self.db.execute("UPDATE sector_sessions SET status='CLOSED',revision=revision+1 WHERE id='s1'")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO floor_group_tables VALUES('g','s1','t1')")
 def test_session_layout_is_separate_from_permanent_table(self):
  self.session();migrate(self.db)
  self.db.execute("INSERT INTO sector_documents VALUES('t1','shop','TABLE','A',0,'{\"capacity\":4,\"zone\":\"Salle\"}')")
  self.db.execute("INSERT INTO floor_session_layout VALUES('s1','shop',6,0,'{}')")
  self.assertEqual(4,json.loads(self.db.execute('SELECT data FROM sector_documents').fetchone()[0])['capacity'])
 def test_session_layout_revision_and_limits(self):
  self.session();migrate(self.db);self.db.execute("INSERT INTO floor_session_layout VALUES('s1','shop',6,0,'{}')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE floor_session_layout SET capacity=7")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE floor_session_layout SET capacity=25,revision=revision+1")
  self.db.execute("UPDATE floor_session_layout SET capacity=7,revision=revision+1")
 def test_closed_session_layout_not_projected_into_next_session(self):
  self.session();migrate(self.db);self.db.execute("INSERT INTO floor_session_layout VALUES('s1','shop',6,0,'{}')")
  self.db.execute("UPDATE sector_sessions SET status='CLOSED',revision=revision+1 WHERE id='s1'");self.session('s2',table='t1')
  self.assertEqual([],self.db.execute("SELECT l.* FROM floor_session_layout l JOIN sector_sessions s ON s.id=l.session WHERE l.store=? AND s.status='OPEN'",('shop',)).fetchall())
 def test_transaction_rolls_back_both_temporary_layouts(self):
  self.session();self.session('s2',table='t2');migrate(self.db);self.db.commit()
  with self.assertRaises(sqlite3.IntegrityError):
   with self.db:
    self.db.execute("INSERT INTO floor_session_layout VALUES('s1','shop',3,0,'{}')");self.db.execute("INSERT INTO floor_session_layout VALUES('s2','shop',25,0,'{}')")
  self.assertEqual(0,self.db.execute('SELECT COUNT(*) FROM floor_session_layout').fetchone()[0])
 def test_production_common_bill_uses_one_sale_and_frozen_orders(self):
  s=(K/'LocalCommerce.kt').read_text().split('"GROUP_PAY" -> {',1)[1].split('"MOVE" -> {',1)[0]
  self.assertEqual(1,s.count('val sold=sale('));self.assertIn('servedGroup=gid',s);self.assertIn('FloorServicePolicy.exactOrders',s);self.assertIn('if(!outstanding',s)
 def test_production_capacity_never_updates_table_document(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun floorLayoutWrite(',1)[1].split('private fun closeGroup(',1)[0]
  self.assertIn('protectedFloorSeats',s);self.assertNotIn('UPDATE sector_documents',s)
 def test_production_table_group_includes_future_seats_and_table_orders(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun groupMembers(',1)[1].split('private fun effectiveFloorCapacity',1)[0]
  self.assertIn('floor_group_tables',s);self.assertIn('sector_orders',s);self.assertIn('listOf("")',s)
 def test_all_new_ui_callbacks_connected(self):
  s=(K/'SectorScreens.kt').read_text()
  for method in ['createFloorTableGroup','setFloorSessionCapacity','transferFloorTemporaryPlace']:self.assertIn('repo.'+method+'(',s)
  ui=(K/'FloorPlanScreens.kt').read_text();self.assertIn('Réunir des tables',ui);self.assertIn('FloorTemporaryCapacityDialog',ui);self.assertIn('points.zipWithNext()',ui)
 def test_invoice_snapshot_has_group_and_per_order_allocation(self):
  s=(K/'LocalCommerce.kt').read_text();self.assertIn('snap.put("restaurantGroup",servedGroup).put("restaurantAllocations"',s)
 def test_grouped_table_cannot_bypass_common_bill(self):
  s=(K/'LocalCommerce.kt').read_text().split('"PAY" -> {',1)[1].split('"CLOSE" -> {',1)[0];self.assertIn('FLOOR_TABLE_GROUP_ACTIVE',s)
 def test_effective_capacity_used_for_installation_and_move(self):
  s=(K/'LocalCommerce.kt').read_text();self.assertIn('effectiveFloorCapacity(existingSession,doc)',s);self.assertIn('effectiveFloorCapacity(existingTarget,doc)',s);self.assertIn('effectiveFloorCapacity(sessionRow,doc)',s)
 def test_session_layout_scope_rejects_other_store_and_closed_session(self):
  self.session();migrate(self.db)
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO floor_session_layout VALUES('s1','other',6,0,'{}')")
  self.db.execute("UPDATE sector_sessions SET status='CLOSED',revision=revision+1 WHERE id='s1'")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO floor_session_layout VALUES('s1','shop',6,0,'{}')")
 def test_common_group_remains_for_seated_people_without_orders(self):
  s=(K/'LocalCommerce.kt').read_text().split('"GROUP_PAY" -> {',1)[1].split('"MOVE" -> {',1)[0]
  self.assertIn('!outstanding && !stillSeated',s)
if __name__=='__main__':unittest.main()
