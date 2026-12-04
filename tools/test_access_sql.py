"""Run actual access schema/queries in SQLite. Does not execute Kotlin or Android Keystore."""
from pathlib import Path
import unittest,sqlite3,re,json
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class AccessSqlTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  self.db.executescript((ROOT/'android-client/app/src/main/assets/access_schema.sql').read_text())
  self.db.execute("INSERT INTO companies VALUES('co','Commerce test')")
  self.db.execute("INSERT INTO stores VALUES('a','co','Magasin A','AAA',0)")
  self.db.execute("INSERT INTO stores VALUES('b','co','Magasin B','BBB',1)")
  self.db.execute("INSERT INTO roles VALUES('OWNER','Propriétaire','[\"stock.read\"]')")
  self.db.execute("INSERT INTO roles VALUES('CUSTOM-X','Lecture','[\"stock.read\"]')")
  self.db.execute("INSERT INTO users(id,login,name,enabled,salt,verifier,iterations) VALUES('u','test','Test',1,'salt-test','verifier-test',600000)")
  self.db.execute("INSERT INTO memberships VALUES('u','a','CUSTOM-X')");self.db.commit()
 def tearDown(self):self.db.close()
 def test_all_repository_sql_prepares(self):
  queries=re.findall(r'(?:rows|row|write)\("([^"\n]+)"',(K/'SecurityRepository.kt').read_text())
  self.assertGreater(len(queries),30)
  for sql in queries:self.db.execute('EXPLAIN '+sql,[None]*sql.count('?'))
 def test_duplicate_store_code_rejected(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO stores VALUES('c','co','C','AAA',0)")
 def test_duplicate_login_rejected(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO users(id,login,name,enabled,salt,verifier,iterations) VALUES('v','test','V',1,'s','v',600000)")
 def test_membership_is_store_scoped(self):
  self.assertIsNone(self.db.execute("SELECT role FROM memberships WHERE user=? AND store=?",('u','b')).fetchone())
 def test_missing_role_rejected(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO memberships VALUES('u','b','missing')")
 def test_missing_user_rejected(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO memberships VALUES('missing','b','OWNER')")
 def test_role_update_preserves_membership(self):
  self.db.execute("UPDATE roles SET permissions=? WHERE id=?",('["sale.read"]','CUSTOM-X'))
  self.assertEqual(('CUSTOM-X',),self.db.execute("SELECT role FROM memberships WHERE user='u'").fetchone())
 def test_role_revision_invalidates_all_members(self):
  self.db.execute("UPDATE users SET revision=revision+1 WHERE id IN (SELECT user FROM memberships WHERE role=?)",('CUSTOM-X',))
  self.assertEqual((1,),self.db.execute("SELECT revision FROM users WHERE id='u'").fetchone())
 def test_password_reset_requires_change_and_increments_revision(self):
  self.db.execute("UPDATE users SET salt=?,verifier=?,iterations=?,must_change=?,failures=0,locked_until=0,revision=revision+1 WHERE id=?",('new-salt','new-verifier',600000,1,'u'))
  self.assertEqual((1,1,0,0),self.db.execute("SELECT must_change,revision,failures,locked_until FROM users WHERE id='u'").fetchone())
 def test_access_revocation_removes_only_target_store(self):
  self.db.execute("INSERT INTO memberships VALUES('u','b','CUSTOM-X')")
  self.db.execute("DELETE FROM memberships WHERE user=? AND store=?",('u','a'))
  self.assertEqual([('b',)],self.db.execute("SELECT store FROM memberships WHERE user='u'").fetchall())
 def test_event_update_forbidden(self):
  self.db.execute("INSERT INTO security_events(id,at,actor,store,event,target,reason) VALUES('e','now','u','a','TEST','u','motif')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE security_events SET reason='changed'")
 def test_event_delete_forbidden(self):
  self.db.execute("INSERT INTO security_events(id,at,actor,store,event,target,reason) VALUES('e','now','u','a','TEST','u','motif')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("DELETE FROM security_events")
 def test_transaction_rolls_back_password_if_audit_fails(self):
  with self.assertRaises(sqlite3.IntegrityError):
   with self.db:
    self.db.execute("UPDATE users SET verifier='changed',revision=revision+1 WHERE id='u'")
    self.db.execute("INSERT INTO security_events(id,at,actor,store,event,target,reason) VALUES('e',NULL,'u','a','TEST','u','reason')")
  self.assertEqual(('verifier-test',0),self.db.execute("SELECT verifier,revision FROM users WHERE id='u'").fetchone())
 def test_weak_hash_parameters_rejected(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE users SET iterations=1")
 def test_invalid_sector_rejected(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE stores SET sector=9")
 def test_store_rename_keeps_identity(self):
  self.db.execute("UPDATE stores SET name=?,code=?,sector=? WHERE id=?",('Nouveau nom','NEW',3,'a'))
  self.assertEqual(('a',),self.db.execute("SELECT store FROM memberships WHERE user='u'").fetchone())
if __name__=='__main__':unittest.main()
