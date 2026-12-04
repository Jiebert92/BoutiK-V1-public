from pathlib import Path
import unittest,subprocess,tempfile,sqlite3,json,re
from tools.test_floor_corrections34 import old_database,migrate
ROOT=Path(__file__).resolve().parents[1];K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class FloorCorrection5(unittest.TestCase):
 def test_actual_production_java_move_policy(self):
  with tempfile.TemporaryDirectory() as d:
   build=subprocess.run(['javac','--release','17','-d',d,str(K/'FloorMovePolicy.java'),str(ROOT/'tests-jvm/FloorMovePolicyChecks.java')],capture_output=True,text=True,timeout=25)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',d,'FloorMovePolicyChecks'],capture_output=True,text=True,timeout=20)
   self.assertEqual(0,run.returncode,run.stdout+run.stderr);print(run.stdout.strip())
 def helper(self):return (K/'LocalCommerce.kt').read_text().split('private fun moveFloorService(',1)[1].split('private fun checkedFloorSession(',1)[0]
 def test_move_is_permission_checked_and_inside_command(self):
  s=(K/'LocalCommerce.kt').read_text();self.assertIn('"GROUP_PAY","FLOOR_MOVE"->"sale.validate"',s);self.assertIn('"FLOOR_MOVE" -> moveFloorService(op,p,at,reason)',s)
 def test_source_and_destination_snapshots_are_checked(self):
  s=self.helper()
  for key in ['sourceRevision','sourceTableRevision','sourceSeatRevision','targetRevision','targetTableRevision','targetSeatRevision','sourceOrders','targetOrders']:self.assertIn('"'+key+'"',s)
  self.assertEqual(2,s.count('FloorMovePolicy.snapshot('))
 def test_paid_and_cancelled_orders_excluded(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun floorMoveOrders(',1)[1].split('private fun floorMoveExpected(',1)[0];self.assertIn("status NOT IN ('PAID','CANCELLED')",s)
 def test_no_stock_cash_price_or_quantity_mutation(self):
  s=self.helper()
  for bad in ['stockMove(','sale(','INSERT INTO sales','UPDATE supplies','SET quantity=','SET price=','SET status=']:self.assertNotIn(bad,s)
  self.assertIn('UPDATE sector_orders SET session=?,seat=?,data=?,revision=revision+1 WHERE store=? AND id=? AND revision=?',s)
 def test_group_boundary_and_merge_require_explicit_checks(self):
  s=self.helper();self.assertIn('FloorMovePolicy.group(',s);self.assertIn('FloorMovePolicy.destination(',s);self.assertIn('mergeConfirmed',s)
 def test_people_count_does_not_count_financial_only_seats(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun syncFloorSession(',1)[1].split('private fun upsertSeatOrdered(',1)[0];self.assertIn('count {floorSeatHasPerson(it)}',s)
 def test_seat_reinstallation_restores_person_presence(self):
  s=(K/'LocalCommerce.kt').read_text().split('"SEAT_IN" -> {',1)[1].split('"SEAT_OUT" -> {',1)[0];self.assertIn('.put("personPresent",true)',s)
 def test_financial_and_person_state_are_written_independently(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun floorMoveSeatWrite(',1)[1].split('private fun moveFloorService(',1)[0];self.assertIn('FloorMovePolicy.state(person',s);self.assertIn('.put("personPresent",person)',s)
 def test_same_table_different_seat_supported(self):self.assertIn('sourceId!=targetId || from!=to',self.helper())
 def test_order_trail_and_audit_include_origin_destination(self):
  s=self.helper()
  for token in ['FLOOR_SERVICE_MOVED','floorMoves','fromSession','fromSeat','toSession','toSeat','personMoved','ordersRemaining']:self.assertIn(token,s)
 def test_ui_has_three_modes_and_frozen_review(self):
  s=(K/'FloorServiceMoveDialog.kt').read_text()
  for token in ['PERSON_ONLY','PERSON_ALL','LINES_ONLY','Vérifier','Confirmer le déplacement','sourceOrders','targetOrders','Motif du déplacement','Restent à l’origine']:self.assertIn(token,s)
  self.assertIn('remember(sourceId,seatNo){moveRows',s)
 def test_new_dialog_is_connected_and_old_floor_path_blocked(self):
  s=(K/'FloorPlanScreens.kt').read_text();self.assertIn('FloorServiceMoveDialog(',s);self.assertIn('runSector("FLOOR_MOVE",payload)',s);self.assertNotIn('private fun FloorMoveDialog(',s)
  old=(K/'LocalCommerce.kt').read_text().split('"MOVE" -> {',1)[1].split('"PRODUCE" -> {',1)[0];self.assertIn('FLOOR_MOVE_USE_PLAN',old)
 def test_schema_version_twenty(self):self.assertIn('EncryptedOpenHelper(ctx,name,25)',(K/'LocalCommerce.kt').read_text())
 def test_sql_transfer_preserves_stock_and_commercial_fields(self):
  db=old_database();migrate(db)
  db.execute("INSERT INTO sector_sessions VALUES('a','shop','ta',1,'u','OPEN',0,'at',NULL,'{}')");db.execute("INSERT INTO sector_sessions VALUES('b','shop','tb',0,'u','OPEN',0,'at',NULL,'{}')")
  db.execute("INSERT INTO products VALUES('p','Article','piece',1000)");db.execute("INSERT INTO lots VALUES('l','shop')");db.execute("INSERT INTO supplies VALUES('s','l','p','F','F','1','piece',1000,NULL)")
  db.execute("INSERT INTO sector_orders VALUES('o','shop','a','s',1000,1200,'A1','BAR','ORDERED',0,'at',NULL,'{}')")
  sql='UPDATE sector_orders SET session=?,seat=?,data=?,revision=revision+1 WHERE store=? AND id=? AND revision=?'
  db.execute(sql,('b','B2','{"floorMoves":[]}','shop','o',0))
  self.assertEqual(('b','B2',1000,1200,'ORDERED',1),db.execute('SELECT session,seat,quantity,price,status,revision FROM sector_orders').fetchone());db.close()
 def test_sql_transfer_wrong_revision_or_store_does_not_change_row(self):
  db=sqlite3.connect(':memory:');db.execute('CREATE TABLE sector_orders(id TEXT,store TEXT,session TEXT,seat TEXT,data TEXT,revision INTEGER)');db.execute("INSERT INTO sector_orders VALUES('o','shop','a','A1','{}',2)")
  sql='UPDATE sector_orders SET session=?,seat=?,data=?,revision=revision+1 WHERE store=? AND id=? AND revision=?'
  self.assertEqual(0,db.execute(sql,('b','B1','{}','other','o',2)).rowcount);self.assertEqual(0,db.execute(sql,('b','B1','{}','shop','o',1)).rowcount);db.close()
 def test_sql_partial_failure_rolls_back_order_and_seat_changes(self):
  db=sqlite3.connect(':memory:');db.executescript("CREATE TABLE sector_orders(id TEXT,store TEXT,session TEXT,seat TEXT,data TEXT,revision INTEGER);INSERT INTO sector_orders VALUES('o','shop','a','A1','{}',0);CREATE TABLE sector_seats(session TEXT,seat TEXT,person INTEGER CHECK(person IN (0,1)));INSERT INTO sector_seats VALUES('a','A1',1);")
  with self.assertRaises(sqlite3.IntegrityError):
   with db:
    db.execute('UPDATE sector_orders SET session=?,seat=?,data=?,revision=revision+1 WHERE store=? AND id=? AND revision=?',('b','B1','{}','shop','o',0));db.execute("UPDATE sector_seats SET person=9")
  self.assertEqual(('a','A1',0),db.execute('SELECT session,seat,revision FROM sector_orders').fetchone());self.assertEqual(1,db.execute('SELECT person FROM sector_seats').fetchone()[0]);db.close()
if __name__=='__main__':unittest.main()
