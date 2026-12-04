from pathlib import Path
import sqlite3,unittest,re
ROOT=Path(__file__).resolve().parents[1];A=ROOT/'android-client/app/src/main/assets';K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
SCHEMAS=['schema','cash_schema','accounts_schema','inventory_schema','catalog_schema','cost_schema','stock_schema','commercial_schema','sector_schema','alert_schema','floor_schema','mode_schema','order_schema','photo_schema','reference_schema','units_schema','category_thumb_schema','international_schema','floor_zones_schema','floor_service_schema','preparation_schema','integrity_b12_schema','governance_b34_schema','transversal_v23_schema','capital_v24_schema','sale_cost_v25_schema']
class SectorSchemaTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  for f in SCHEMAS:self.db.executescript((A/(f+'.sql')).read_text())
  self.db.execute("INSERT INTO operations VALUES('op','a','u','d','f','{}','now')")
  self.db.execute("INSERT INTO products VALUES('p','Article','piece',100)")
  for store in ['a','b']:
   self.db.execute('INSERT INTO lots VALUES(?,?)',('lot'+store,store))
   self.db.execute("INSERT INTO supplies VALUES(?,?,'p','F','I','10','piece',10000,NULL)",('s'+store,'lot'+store))
 def tearDown(self):self.db.close()
 def unit(self,supply='sa',store='a',imei='123456789012345',serial=None):self.db.execute("INSERT INTO sector_units VALUES(?,?,'IMEI',?,?,'NEW','GOOD',NULL,'NONE',0,'{}')",(supply,store,imei,serial))
 def session(self,id='session',store='a',table=None):self.db.execute("INSERT INTO sector_sessions VALUES(?,?,?,2,'Serveur','OPEN',0,'now',NULL,'{}')",(id,store,table))
 def order(self,id='order',session='session',store='a',supply='sa'):self.db.execute("INSERT INTO sector_orders VALUES(?,?,?,?,1000,100,'','BAR','ORDERED',0,'now',NULL,'{}')",(id,store,session,supply))
 def test_all_new_literal_sql_prepares(self):
  s=(K/'LocalCommerce.kt').read_text();s=s[s.index('    private fun sectorProduct'):s.index('    private fun commercialSale')]
  sqls=re.findall(r'"((?:SELECT|INSERT INTO|UPDATE|DELETE FROM)[^"\n]+)"',s)
  self.assertGreater(len(sqls),40)
  for sql in sqls:self.db.execute('EXPLAIN '+sql,[None]*sql.count('?'))
 def test_unit_cross_store_denied(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.unit(store='b')
 def test_imei_unique_across_stores(self):
  self.unit()
  with self.assertRaises(sqlite3.IntegrityError):self.unit('sb','b')
 def test_serial_unique(self):
  self.unit(serial='SERIAL')
  with self.assertRaises(sqlite3.IntegrityError):self.unit('sb','b','223456789012345','SERIAL')
 def test_na_can_be_explicit_for_multiple_units(self):
  for sid,store in [('sa','a'),('sb','b')]:self.db.execute("INSERT INTO sector_units VALUES(?,?,'NA',NULL,NULL,'NEW','GOOD',NULL,'NONE',0,'{}')",(sid,store))
  self.assertEqual(2,self.db.execute('SELECT COUNT(*) FROM sector_units').fetchone()[0])
 def test_identity_immutable(self):
  self.unit()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE'):self.db.execute("UPDATE sector_units SET imei='0'")
 def test_food_cross_store_denied(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.db.execute("INSERT INTO sector_food VALUES('sa','b','B','NA',NULL,'{}')")
 def test_batch_is_distinct_from_supply_lot(self):
  self.db.execute("INSERT INTO sector_food VALUES('sa','a','FAB-01','PHYSICAL','2027-01-01','{}')")
  self.assertEqual(('lota','FAB-01'),self.db.execute('SELECT s.lot,f.batch FROM supplies s JOIN sector_food f ON f.supply=s.id').fetchone())
 def test_food_immutable(self):
  self.db.execute("INSERT INTO sector_food VALUES('sa','a','B','NA',NULL,'{}')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE'):self.db.execute('DELETE FROM sector_food')
 def test_split_cannot_cross_store(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.db.execute("INSERT INTO sector_splits VALUES('split','a','sa','sb','CUT',1000,'{}','op')")
 def test_split_cannot_reference_itself(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.db.execute("INSERT INTO sector_splits VALUES('split','a','sa','sa','CUT',1000,'{}','op')")
 def test_one_open_session_per_table(self):
  self.session(table='table')
  with self.assertRaises(sqlite3.IntegrityError):self.session('second',table='table')
 def test_multiple_sessions_without_floor_allowed(self):self.session();self.session('second')
 def test_closed_session_cannot_reopen(self):
  self.session();self.db.execute("UPDATE sector_sessions SET status='CLOSED',revision=1")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SESSION_CHANGED'):self.db.execute("UPDATE sector_sessions SET status='OPEN',revision=2")
 def test_stale_session_revision_denied(self):
  self.session()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SESSION_CHANGED'):self.db.execute('UPDATE sector_sessions SET revision=2')
 def test_order_cross_store_denied(self):
  self.session()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.order(store='b')
 def test_order_wrong_supply_store_denied(self):
  self.session()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.order(supply='sb')
 def test_order_on_closed_session_denied(self):
  self.session();self.db.execute("UPDATE sector_sessions SET status='CLOSED',revision=1")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.order()
 def test_order_price_immutable(self):
  self.session();self.order()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_ORDER_CHANGED'):self.db.execute('UPDATE sector_orders SET price=1,revision=1')
 def test_paid_order_immutable(self):
  self.session();self.order();self.db.execute("UPDATE sector_orders SET status='PAID',revision=1")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_ORDER_CHANGED'):self.db.execute("UPDATE sector_orders SET status='SERVED',revision=2")
 def test_serving_does_not_make_invoice(self):
  self.session();self.order();self.db.execute("UPDATE sector_orders SET status='SERVED',revision=1")
  self.assertEqual(0,self.db.execute('SELECT COUNT(*) FROM sales').fetchone()[0])
 def test_consumption_cannot_duplicate(self):
  self.session();self.order();self.db.execute("INSERT INTO sector_order_consumptions VALUES('order',1000,'{}','now','op')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO sector_order_consumptions VALUES('order',1000,'{}','now','op')")
 def test_container_negative_denied(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_CONTAINER_NEGATIVE'):self.db.execute("INSERT INTO sector_container_moves VALUES('c','a','Bouteille','EMPTY',-1000,'ref','op')")
 def test_container_compartments_independent(self):
  self.db.execute("INSERT INTO sector_container_moves VALUES('c','a','Bouteille','FULL',1000,'ref','op')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_CONTAINER_NEGATIVE'):self.db.execute("INSERT INTO sector_container_moves VALUES('d','a','Bouteille','EMPTY',-1000,'ref','op')")
 def test_container_store_independent(self):
  self.db.execute("INSERT INTO sector_container_moves VALUES('c','a','Bouteille','FULL',1000,'ref','op')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_CONTAINER_NEGATIVE'):self.db.execute("INSERT INTO sector_container_moves VALUES('d','b','Bouteille','FULL',-1000,'ref','op')")
 def test_transferred_unit_preserves_identity_without_duplicate_imei(self):
  self.unit();self.db.execute("INSERT INTO sector_unit_links VALUES('sb','sa','b')")
  self.assertEqual(('123456789012345','sa'),self.db.execute("SELECT imei,identity_supply FROM sector_unit_current WHERE supply='sb'").fetchone());self.assertEqual(1,self.db.execute('SELECT COUNT(*) FROM sector_units').fetchone()[0])
 def test_unit_alias_scope_denied(self):
  self.unit()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.db.execute("INSERT INTO sector_unit_links VALUES('sb','sa','a')")
 def test_unit_alias_cannot_replace_original(self):
  self.unit()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'SECTOR_SCOPE'):self.db.execute("INSERT INTO sector_unit_links VALUES('sa','sa','a')")
 def test_photo_immutable(self):
  self.db.execute("INSERT INTO sector_photos VALUES('photo','a','p','sa','Article','hash','base64','now','op')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE'):self.db.execute('DELETE FROM sector_photos')
 def test_portion_offer_is_not_sale(self):
  self.db.execute("INSERT INTO sector_portion_events VALUES('gift','a','sa',1000,'OFFERED','now','op')")
  self.assertEqual(0,self.db.execute('SELECT COUNT(*) FROM sales').fetchone()[0])
 def test_yield_observation_unique_per_count_and_pack(self):
  sql="INSERT INTO sector_yield_observations VALUES(?,'a','p','pack','count','sa',1000,900,1,'{}','op')"
  self.db.execute(sql,('one',))
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute(sql,('two',))
if __name__=='__main__':unittest.main()
