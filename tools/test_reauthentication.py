from pathlib import Path
import unittest,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class ReauthenticationTests(unittest.TestCase):
 def test_actual_production_approval_window(self):
  with tempfile.TemporaryDirectory() as tmp:
   build=subprocess.run(['javac','--release','17','-d',tmp,str(K/'ReauthenticationWindow.java'),str(ROOT/'tests-jvm/ReauthenticationChecks.java')],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',tmp,'ReauthenticationChecks'],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,run.returncode,run.stderr);self.assertIn('TOTAL 10',run.stdout)
 def test_sensitive_owner_guard_requires_fresh_approval(self):
  source=(K/'SecurityRepository.kt').read_text().split('private fun owner(',1)[1].split('fun reauthenticateOwner',1)[0]
  self.assertIn('if(requireFresh)approvals.requireFresh(token)',source)
 def test_approval_is_only_after_password_verification_and_audit(self):
  source=(K/'SecurityRepository.kt').read_text().split('fun reauthenticateOwner',1)[1].split('fun logout',1)[0]
  self.assertLess(source.index('verifyPassword('),source.index('approvals.grant(token)'))
  self.assertLess(source.index('event('),source.index('approvals.grant(token)'))
 def test_ui_reauthenticates_sensitive_forms(self):
  source=(K/'AccessScreens.kt').read_text()
  self.assertIn('repo.reauthenticateOwner(token,ownerSecret)',source)
  # Refonte : la fiche employé (« employee ») rejoint les formulaires
  # sensibles qui exigent une ré-authentification du propriétaire.
  self.assertIn('setOf("user","store","role","access","status","employee")',source)
 def test_lock_clears_approval(self):
  source=(K/'SecurityRepository.kt').read_text()
  self.assertIn('fun lockAll() {approvals.clear();tickets.clear()}',source)
if __name__=='__main__':unittest.main()
