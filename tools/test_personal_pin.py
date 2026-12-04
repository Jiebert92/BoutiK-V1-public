from pathlib import Path
import unittest,subprocess,tempfile,sqlite3
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
A=ROOT/'android-client/app/src/main/assets'
class PersonalPinTests(unittest.TestCase):
 def test_production_policy_on_jvm(self):
  with tempfile.TemporaryDirectory() as tmp:
   build=subprocess.run(['javac','--release','17','-d',tmp,str(K/'PersonalPinPolicy.java'),str(ROOT/'tests-jvm/PersonalPinChecks.java')],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',tmp,'PersonalPinChecks'],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,run.returncode,run.stderr);self.assertIn('TOTAL 13',run.stdout)
 def test_pin_migration_preserves_password_and_adds_empty_pin(self):
  db=sqlite3.connect(':memory:')
  db.executescript((A/'access_schema.sql').read_text().replace(',pin_salt TEXT,pin_verifier TEXT',''))
  db.execute("INSERT INTO users(id,login,name,enabled,salt,verifier,iterations) VALUES('u','test','Test',1,'salt-test','verifier-test',600000)")
  db.executescript((A/'access_migration_3_4.sql').read_text())
  self.assertEqual(('salt-test','verifier-test',None,None),db.execute('SELECT salt,verifier,pin_salt,pin_verifier FROM users').fetchone());db.close()
 def test_pin_is_personal_and_requires_current_password(self):
  source=(K/'SecurityRepository.kt').read_text().split('fun setPersonalPin',1)[1].split('// A code recovers',1)[0]
  self.assertIn('val t=ticket(token)',source);self.assertIn('verifyPassword(user,currentPassword)',source)
  self.assertIn('t.user+":pin"',source);self.assertNotIn('uid:',source)
 def test_pin_and_password_share_attempt_counter(self):
  source=(K/'SecurityRepository.kt').read_text()
  self.assertIn('verifyPassword(user,password,usePin)',source)
  self.assertIn('val verifier=if(usePin)user?.get("pin_verifier") else user?.get("verifier")',source)
  self.assertIn('failures=?,locked_until=? WHERE id=?',source)
 def test_password_reset_disables_old_pin(self):
  source=(K/'SecurityRepository.kt').read_text().split('private fun replacePassword',1)[1].split('fun resetUserPassword',1)[0]
  self.assertIn('pin_salt=NULL,pin_verifier=NULL',source)
if __name__=='__main__':unittest.main()
