from pathlib import Path
import unittest,sqlite3,json
ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'android-client/app/src/main/assets'
class AccessMigrationTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  self.db.executescript((ROOT/'evidence/CP-BLOC02B/access_schema_v1.sql').read_text())
  self.db.execute("INSERT INTO companies VALUES('co','Entreprise test')")
  self.db.execute("INSERT INTO stores VALUES('s','co','Magasin test','TST',0)")
  self.db.execute("INSERT INTO roles VALUES('OWNER','Propriétaire','[]')")
  self.db.execute("INSERT INTO users(id,login,name,enabled,salt,verifier,iterations) VALUES('u','owner','Test',1,'salt-test','verifier-test',600000)")
  self.db.execute("INSERT INTO memberships VALUES('u','s','OWNER')")
  self.db.execute("INSERT INTO settings VALUES('owner','u')")
  self.db.execute("INSERT INTO security_events VALUES('old','now','u','s','LOGIN','u','Connexion')")
  self.db.commit()
  self.tables=['companies','stores','roles','users','memberships','settings']
  self.columns={t:','.join(row[1] for row in self.db.execute('PRAGMA table_info('+t+')')) for t in self.tables}
  self.before={t:self.db.execute('SELECT '+self.columns[t]+' FROM '+t).fetchall() for t in self.tables}
  # Same individual statements used by Android SQLiteOpenHelper upgrade.
  with self.db:
   for name in ['access_migration_1_2.sql','access_migration_2_3.sql','access_migration_3_4.sql']:
    for line in (ASSETS/name).read_text().splitlines():
     if line.strip():self.db.execute(line)
 def tearDown(self):self.db.close()
 def test_all_identity_and_credential_rows_preserved(self):
  for table,rows in self.before.items():self.assertEqual(rows,self.db.execute('SELECT '+self.columns[table]+' FROM '+table).fetchall())
 def test_old_event_not_fabricated(self):
  self.assertEqual(('old','now','u','s','LOGIN','u','Connexion','{}','{}'),self.db.execute('SELECT * FROM security_events').fetchone())
 def test_append_structured_before_after(self):
  self.db.execute("INSERT INTO security_events VALUES('new','later','u','s','ACCESS_CHANGED','v','Test',?,?)",('{"role":"EMPLOYEE"}','{"role":"SELLER"}'))
  before,after=self.db.execute("SELECT before_state,after_state FROM security_events WHERE id='new'").fetchone()
  self.assertEqual('EMPLOYEE',json.loads(before)['role']);self.assertEqual('SELLER',json.loads(after)['role'])
 def test_migrated_events_cannot_be_updated(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE security_events SET before_state='changed'")
 def test_migrated_events_cannot_be_deleted(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('DELETE FROM security_events')
 def test_fresh_schema_matches_migrated_columns(self):
  fresh=sqlite3.connect(':memory:');fresh.executescript((ASSETS/'access_schema.sql').read_text())
  for table in [*self.before,'security_events']:
   self.assertEqual(self.db.execute('PRAGMA table_info('+table+')').fetchall(),fresh.execute('PRAGMA table_info('+table+')').fetchall())
  fresh.close()
if __name__=='__main__':unittest.main()
