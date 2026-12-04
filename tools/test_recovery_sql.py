from pathlib import Path
import unittest,sqlite3
ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'android-client/app/src/main/assets'
class RecoverySqlTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  self.db.executescript((A/'access_schema.sql').read_text())
  self.db.execute("INSERT INTO companies VALUES('co','Test')")
  self.db.execute("INSERT INTO stores VALUES('s','co','Test','TST',0)")
  self.db.execute("INSERT INTO roles VALUES('OWNER','Propriétaire','[]')")
  self.db.execute("INSERT INTO users(id,login,name,enabled,salt,verifier,iterations) VALUES('u','owner','Test',1,'salt-test','verifier-test',600000)")
  self.db.execute("INSERT INTO memberships VALUES('u','s','OWNER')")
  self.db.execute("INSERT INTO settings VALUES('owner','u')")
  self.db.commit()
 def tearDown(self):self.db.close()
 def issue(self,digest='digest-test'):
  self.db.execute("INSERT OR REPLACE INTO owner_recovery(user,digest,created_at,expires_at,used_at,failures,locked_until) VALUES(?,?,?,?,NULL,0,0)",('u',digest,100,1000));self.db.commit()
 def test_one_code_per_owner(self):
  self.issue();self.issue('replacement-test')
  self.assertEqual([('replacement-test',)],self.db.execute('SELECT digest FROM owner_recovery').fetchall())
 def test_used_code_is_not_active(self):
  self.issue();self.db.execute('UPDATE owner_recovery SET used_at=200 WHERE user=?',('u',))
  self.assertIsNone(self.db.execute('SELECT digest FROM owner_recovery WHERE user=? AND used_at IS NULL',('u',)).fetchone())
 def test_expiry_boundary(self):
  self.issue()
  for now,expected in [(99,False),(100,True),(999,True),(1000,False)]:
   row=self.db.execute('SELECT digest FROM owner_recovery WHERE user=? AND used_at IS NULL AND created_at<=? AND expires_at>?',('u',now,now)).fetchone()
   self.assertEqual(expected,row is not None)
 def test_rotation_clears_previous_attempt_state(self):
  self.issue();self.db.execute('UPDATE owner_recovery SET failures=4,locked_until=500,used_at=200');self.db.commit();self.issue('new-test')
  self.assertEqual((None,0,0),self.db.execute('SELECT used_at,failures,locked_until FROM owner_recovery').fetchone())
 def test_missing_owner_rejected(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO owner_recovery VALUES('missing','d',1,2,NULL,0,0)")
 def test_invalid_expiry_rejected(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO owner_recovery VALUES('u','d',2,1,NULL,0,0)")
 def test_password_and_code_rollback_together_on_audit_failure(self):
  self.issue()
  with self.assertRaises(sqlite3.IntegrityError):
   with self.db:
    self.db.execute("UPDATE users SET verifier='changed',revision=revision+1 WHERE id='u'")
    self.db.execute("UPDATE owner_recovery SET used_at=200 WHERE user='u'")
    self.db.execute("INSERT INTO security_events(id,at,actor,store,event,target,reason) VALUES('e',NULL,'u','s','OWNER_RECOVERED','u','test')")
  self.assertEqual(('verifier-test',0),self.db.execute('SELECT verifier,revision FROM users').fetchone())
  self.assertEqual((None,),self.db.execute('SELECT used_at FROM owner_recovery').fetchone())
 def test_version_two_migration_adds_only_recovery_table(self):
  old=sqlite3.connect(':memory:')
  source=(A/'access_schema.sql').read_text()
  old.executescript('\n'.join(l for l in source.splitlines() if not l.startswith('CREATE TABLE owner_recovery')))
  before={row[0] for row in old.execute("SELECT name FROM sqlite_master WHERE type='table'")}
  old.executescript((A/'access_migration_2_3.sql').read_text())
  after={row[0] for row in old.execute("SELECT name FROM sqlite_master WHERE type='table'")}
  self.assertEqual({'owner_recovery'},after-before);old.close()
if __name__=='__main__':unittest.main()
