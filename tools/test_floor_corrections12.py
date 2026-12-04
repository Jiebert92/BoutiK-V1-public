from source_resources import source_with_strings
from pathlib import Path
import unittest,subprocess,tempfile,sqlite3,json,re
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class FloorCorrections12(unittest.TestCase):
 def test_actual_production_java_geometry(self):
  with tempfile.TemporaryDirectory() as d:
   build=subprocess.run(['javac','--release','17','-d',d,str(K/'FloorLayoutPolicy.java'),str(ROOT/'tests-jvm/FloorLayoutPolicyChecks.java')],capture_output=True,text=True,timeout=25)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',d,'FloorLayoutPolicyChecks'],capture_output=True,text=True,timeout=20)
   self.assertEqual(0,run.returncode,run.stdout+run.stderr);print(run.stdout.strip());self.assertIn('production geometry assertions',run.stdout)
 def test_permissions_revision_and_transaction_boundary(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun transferFloorChair(',1)[1].split('@Synchronized fun createFloorZone(',1)[0]
  for token in ['command("catalog.write"','sourceRevision','targetRevision','SECTOR_REVISION','sourceActive','targetActive','FLOOR_CHAIR_TRANSFERRED_OUT','FLOOR_CHAIR_TRANSFERRED_IN']:self.assertIn(token,s)
  self.assertEqual(2,s.count('UPDATE sector_documents SET data=?'))
 def test_rotation_persists_without_capacity_change(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun rotateFloorTable(',1)[1].split('@Synchronized fun transferFloorChair(',1)[0]
  self.assertIn('FloorLayoutPolicy.snapRotation(degrees)',s);self.assertIn('data.put("rotation",angle)',s);self.assertNotIn('put("capacity"',s)
 def test_table_guards_are_in_document_branch_not_details(self):
  s=source_with_strings(K/'LocalCommerce.kt');details=s.split('"DETAILS" -> {',1)[1].split('"DOCUMENT" -> {',1)[0]
  self.assertNotIn('if(kind=="TABLE"',details)
  doc=s.split('"DOCUMENT" -> {',1)[1].split('"SPLIT" -> {',1)[0]
  self.assertIn('FLOOR_ACTIVE_TABLE_STRUCTURE',doc);self.assertIn('FLOOR_DUPLICATE_TABLE_LABEL',doc)
 def test_ui_routes_rotation_and_transfer(self):
  s=source_with_strings(K/'SectorScreens.kt');self.assertIn('repo.rotateFloorTable(',s);self.assertIn('repo.transferFloorChair(',s)
  ui=source_with_strings(K/'FloorPlanScreens.kt')
  for token in ['Tourner +45°','Tourner −45°','Transférer cette chaise ?','currentChairDrop(seatNo,roomX,roomY)','FloorLayoutPolicy.dropParam','rotate(angle.toFloat())']:self.assertIn(token,ui)
 def test_same_geometry_for_render_and_drop(self):
  s=source_with_strings(K/'FloorPlanScreens.kt');self.assertIn('val dimensions=floorDimensions(table)',s);self.assertIn('val dimensions=floorDimensions(target)',s)
 def test_zero_chair_table_is_not_drawn_with_phantom_chair(self):
  s=source_with_strings(K/'FloorPlanScreens.kt');self.assertIn('val capacity = data.optInt("capacity", 0).coerceIn(0, 24)',s)
 def test_physical_transfer_does_not_mutate_bills(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun transferFloorChair(',1)[1].split('@Synchronized fun createFloorZone(',1)[0]
  self.assertNotIn('UPDATE sector_orders',s);self.assertNotIn('UPDATE sector_sessions',s)
 def test_sql_pair_rolls_back_on_second_write_failure(self):
  db=sqlite3.connect(':memory:');db.execute('CREATE TABLE sector_documents(id TEXT PRIMARY KEY,store TEXT,data TEXT,revision INTEGER)')
  db.execute("INSERT INTO sector_documents VALUES('a','s','{}',0)");db.execute("INSERT INTO sector_documents VALUES('b','s','{}',0)");db.commit()
  db.executescript("CREATE TRIGGER reject_b BEFORE UPDATE ON sector_documents WHEN NEW.id='b' BEGIN SELECT RAISE(ABORT,'test failure'); END;")
  sql='UPDATE sector_documents SET data=?,revision=revision+1 WHERE id=? AND store=? AND revision=?'
  with self.assertRaises(sqlite3.IntegrityError):
   with db:db.execute(sql,('{"capacity":3}','a','s',0));db.execute(sql,('{"capacity":5}','b','s',0))
  self.assertEqual([('a',0),('b',0)],db.execute('SELECT id,revision FROM sector_documents ORDER BY id').fetchall());db.close()
 def test_revision_and_store_predicate_prevent_wrong_update(self):
  db=sqlite3.connect(':memory:');db.execute('CREATE TABLE sector_documents(id TEXT PRIMARY KEY,store TEXT,data TEXT,revision INTEGER)');db.execute("INSERT INTO sector_documents VALUES('a','s','{}',2)")
  sql='UPDATE sector_documents SET data=?,revision=revision+1 WHERE id=? AND store=? AND revision=?'
  self.assertEqual(0,db.execute(sql,('{}','a','other',2)).rowcount);self.assertEqual(0,db.execute(sql,('{}','a','s',1)).rowcount);db.close()
if __name__=='__main__':unittest.main()
