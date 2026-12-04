from pathlib import Path
import unittest,subprocess,tempfile,re,hashlib
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class RecoveryCoreTests(unittest.TestCase):
 def test_actual_production_recovery_core(self):
  with tempfile.TemporaryDirectory() as tmp:
   build=subprocess.run(['javac','--release','17','-d',tmp,str(K/'RecoveryCode.java'),str(ROOT/'tests-jvm/RecoveryCodeChecks.java')],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',tmp,'RecoveryCodeChecks'],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,run.returncode,run.stderr);self.assertIn('TOTAL 15',run.stdout)
   vector=re.search(r'^VECTOR (\w+)$',run.stdout,re.M).group(1)
   expected=hashlib.sha256(b'opaline.owner-recovery.v1\0owner-test\0'+b'0123456789ABCDEF'*4).hexdigest()
   self.assertEqual(expected,vector)
 def test_secret_not_persisted_or_audited(self):
  source=(K/'SecurityRepository.kt').read_text().split('fun rotateOwnerRecovery',1)[1]
  self.assertIn('RecoveryCode.digest(t.user,code)',source)
  self.assertNotIn('String(code)',source)
  self.assertNotIn('"code" to',source)
  self.assertNotIn('"digest" to',source)
 def test_recovery_requires_existing_key_and_no_auto_login(self):
  source=(K/'SecurityRepository.kt').read_text().split('fun recoverOwner',1)[1].split('override fun close',1)[0]
  self.assertLess(source.index('vault.requireExistingKey()'),source.index('replacePassword(uid,newPassword,false)'))
  self.assertIn('tickets.clear()',source)
  self.assertNotIn('issue(',source)
 def test_code_cleared_on_lock_and_stale_result(self):
  source=(K/'SecurityViewModel.kt').read_text()
  self.assertIn("else result.getOrNull()?.recoveryCode?.fill('\\u0000')",source)
  lock=source.split('fun lock()',1)[1].split('fun refresh',1)[0]
  self.assertIn("state.recoveryCode?.fill('\\u0000')",lock)
  self.assertIn('recoveryCode=null',lock)
if __name__=='__main__':unittest.main()
