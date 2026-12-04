from pathlib import Path
import unittest,sqlite3,json,subprocess,tempfile
from tools.test_floor_corrections34 import old_database,migrate
ROOT=Path(__file__).resolve().parents[1];A=ROOT/'android-client/app/src/main/assets';K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class PreparationC6(unittest.TestCase):
 template=None
 def setUp(self):
  if type(self).template is None:
   db=old_database();migrate(db)
   db.execute("INSERT INTO products VALUES('p','Produit','piece',1000)");db.commit()
   db.executescript((A/'preparation_schema.sql').read_text())
   type(self).template=db.serialize();db.close()
  self.db=sqlite3.connect(':memory:');self.db.deserialize(type(self).template);self.db.execute('PRAGMA foreign_keys=ON')
 def tearDown(self):self.db.close()
 def station(self,id='k',store='shop',prep=1,active=1,label='Cuisine'):
  self.db.execute('INSERT INTO preparation_stations VALUES(?,?,?,?,?,?)',(store,id,label,prep,active,0))
 def rule(self,prep=1,station='k',store='shop'):
  self.db.execute('INSERT INTO product_preparation_rules VALUES(?,?,?,?,?)',(store,'p',prep,station,0))
 def test_actual_production_java_policy(self):
  with tempfile.TemporaryDirectory() as d:
   build=subprocess.run(['javac','--release','17','-d',d,str(K/'PreparationPolicy.java'),str(ROOT/'tests-jvm/PreparationPolicyChecks.java')],capture_output=True,text=True,timeout=25);self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',d,'PreparationPolicyChecks'],capture_output=True,text=True,timeout=15);self.assertEqual(0,run.returncode,run.stdout+run.stderr);print(run.stdout.strip())
 def test_migration_does_not_infer_product_rule(self):self.assertEqual(0,self.db.execute('SELECT COUNT(*) FROM product_preparation_rules').fetchone()[0])
 def test_rule_accepts_compatible_active_station(self):self.station();self.rule();self.assertEqual(('k',1),self.db.execute('SELECT station,requires_preparation FROM product_preparation_rules').fetchone())
 def test_rule_rejects_incompatible_station(self):
  self.station()
  with self.assertRaises(sqlite3.IntegrityError):self.rule(prep=0)
 def test_rule_rejects_inactive_station(self):
  self.station(active=0)
  with self.assertRaises(sqlite3.IntegrityError):self.rule()
 def test_rule_rejects_other_store(self):
  self.station(store='other')
  with self.assertRaises(sqlite3.IntegrityError):self.rule()
 def test_rule_rejects_unknown_product(self):
  self.station()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO product_preparation_rules VALUES('shop','unknown',1,'k',0)")
 def test_same_station_id_independent_between_stores(self):
  self.station();self.station(store='other',prep=0,label='Comptoir');self.assertEqual(2,self.db.execute('SELECT COUNT(*) FROM preparation_stations').fetchone()[0])
 def test_duplicate_label_rejected_per_store(self):
  self.station()
  with self.assertRaises(sqlite3.IntegrityError):self.station(id='other',label=' cuisine ')
 def test_station_revision_guard(self):
  self.station()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE preparation_stations SET label='Grill'")
  self.db.execute("UPDATE preparation_stations SET label='Grill',revision=revision+1")
 def test_rule_revision_guard(self):
  self.station();self.rule()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE product_preparation_rules SET revision=0")
  self.db.execute("UPDATE product_preparation_rules SET revision=revision+1")
 def test_station_cannot_disable_when_assigned(self):
  self.station();self.rule()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE preparation_stations SET active=0,revision=revision+1")
 def test_station_cannot_change_type_when_assigned(self):
  self.station();self.rule()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE preparation_stations SET requires_preparation=0,revision=revision+1")
 def test_station_rename_allowed_and_does_not_rewrite_orders(self):
  self.station();self.rule();self.db.execute("UPDATE preparation_stations SET label='Cuisine chaude',revision=revision+1");self.assertEqual('k',self.db.execute('SELECT station FROM product_preparation_rules').fetchone()[0])
 def test_rule_update_rechecks_station_type(self):
  self.station();self.rule()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('UPDATE product_preparation_rules SET requires_preparation=0,revision=revision+1')
 def test_failed_rule_change_rolls_back_station_creation(self):
  self.db.commit()
  with self.assertRaises(sqlite3.IntegrityError):
   with self.db:self.station();self.rule(prep=0)
  self.assertEqual(0,self.db.execute('SELECT COUNT(*) FROM preparation_stations').fetchone()[0])
 def test_migration_preserves_existing_order_route_and_data(self):
  # New schema only adds tables/triggers; it never rewrites sector_orders.
  sql=(A/'preparation_schema.sql').read_text();self.assertNotIn('UPDATE sector_orders',sql);self.assertNotIn('DELETE',sql);self.assertNotIn('DROP TABLE',sql)
 def test_order_route_resolved_in_repository_not_payload(self):
  s=(K/'LocalCommerce.kt').read_text().split('"ORDER" -> {',1)[1].split('"ORDER_STATE" -> {',1)[0]
  for token in ['product_preparation_rules','PreparationPolicy.route','PREPARATION_RULE_REQUIRED','ruleRevision','stationRevision','"preparation" to preparation']:self.assertIn(token,s)
  self.assertNotIn('val route=p.getString',s);self.assertNotIn('optString("mode")=="BAR"',s)
 def test_order_snapshot_contains_station_label_and_rule_revision(self):
  s=(K/'LocalCommerce.kt').read_text().split('"ORDER" -> {',1)[1].split('"ORDER_STATE" -> {',1)[0]
  for token in ['stationId','stationLabel','stationRevision','ruleRevision','requiresPreparation']:self.assertIn(token,s)
 def test_whole_seat_service_cannot_fake_preparation(self):
  s=(K/'LocalCommerce.kt').read_text().split('"SEAT_SERVED" -> {',1)[1].split('"GROUP_CREATE" -> {',1)[0]
  self.assertIn('PREPARATION_NOT_READY',s);self.assertNotIn('while(',s);self.assertNotIn('"PREPARING";',s)
 def test_mutations_authorized_and_audited(self):
  s=(K/'LocalCommerce.kt').read_text()
  for method,end in [('initializePreparationStations','savePreparationStation'),('savePreparationStation','saveProductPreparation'),('saveProductPreparation','floorSeatHasPerson')]:
   block=s.split('fun '+method+'(',1)[1].split('fun '+end+'(',1)[0];self.assertIn('command("catalog.write"',block);self.assertIn('log(op,at,',block)
 def test_old_orders_use_snapshot_or_legacy_route(self):
  s=(K/'PreparationScreens.kt').read_text().split('@Composable fun PreparationSettings',1)[0];self.assertIn('optJSONObject("preparation")',s);self.assertIn('LEGACY_KITCHEN',s);self.assertIn('LEGACY_DIRECT',s)
 def test_both_order_entries_use_automatic_dialog(self):
  s=(K/'SectorScreens.kt').read_text();self.assertIn('automaticOrder=Triple(sessionId,seatLabel,false)',s);self.assertIn('automaticOrder=Triple(sid,"",true)',s);self.assertIn('AutomaticServiceOrderDialog(',s);self.assertNotIn('choices("Circuit"',s)
 def test_settings_queue_and_product_editor_connected(self):
  s=(K/'SectorScreens.kt').read_text()
  for token in ['PreparationSettings(','PreparationQueue(','PreparationProductDialog(','repo.saveProductPreparation(']:self.assertIn(token,s)
 def test_new_order_ui_has_no_manual_route_selector(self):
  s=(K/'PreparationScreens.kt').read_text().split('@Composable fun AutomaticServiceOrderDialog',1)[1].split('@Composable fun PreparationQueue',1)[0];self.assertIn('Destination automatique',s);self.assertNotIn('"route" to',s)
 def test_no_delete_station_api_and_pending_guard(self):
  s=(K/'LocalCommerce.kt').read_text().split('fun savePreparationStation(',1)[1].split('fun saveProductPreparation(',1)[0];self.assertIn('PREPARATION_STATION_IN_USE',s);self.assertIn('sector_orders',s);self.assertNotIn('DELETE FROM',s)
 def test_real_v19_order_survives_additive_migration(self):
  db=old_database();migrate(db)
  db.execute("INSERT INTO products VALUES('old','Plat','piece',1000)");db.execute("INSERT INTO lots VALUES('l','shop')")
  db.execute("INSERT INTO supplies VALUES('s','l','old','F','F','1','piece',1000,NULL)")
  db.execute("INSERT INTO sector_sessions VALUES('session','shop',NULL,1,'user','OPEN',0,'at',NULL,'{}')")
  db.execute("INSERT INTO sector_orders VALUES('order','shop','session','s',1000,1000,'','KITCHEN','PREPARING',1,'at',NULL,'{\"old\":true}')")
  before=db.execute('SELECT * FROM sector_orders').fetchall();db.commit();db.executescript((A/'preparation_schema.sql').read_text())
  self.assertEqual(before,db.execute('SELECT * FROM sector_orders').fetchall());self.assertEqual([],db.execute('PRAGMA foreign_key_check').fetchall());db.close()
 def test_inline_setup_and_reload_keep_order_accessible(self):
  s=(K/'PreparationScreens.kt').read_text();self.assertIn('onInitialize',s);self.assertIn('onReload',s)
  host=(K/'SectorScreens.kt').read_text();self.assertIn('onInitialize={preparationWork',host);self.assertIn('onReload={preparationError="";refresh()}',host)
 def test_product_editor_freezes_revisions_while_editing(self):
  s=(K/'PreparationScreens.kt').read_text();self.assertIn('expectedRuleRevision=remember(product)',s);self.assertIn('expectedStationRevision=remember(product,station)',s)
if __name__=='__main__':unittest.main()
