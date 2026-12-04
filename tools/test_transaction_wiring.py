from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class TransactionWiringTests(unittest.TestCase):
 def test_command_is_wrapped_before_authorization_and_sql(self):
  s=(K/'LocalCommerce.kt').read_text()
  self.assertIn('inSessionTransaction {commandAuthorized(permission,op,payload,work)}',s)
  self.assertIn('private fun commandAuthorized',s)
  self.assertIn('transactionBoundary.execute(java.util.concurrent.Callable {work()})',s)
 def test_draft_is_wrapped_too(self):
  s=(K/'LocalCommerce.kt').read_text()
  self.assertIn('inSessionTransaction {saveDraftAuthorized(op,lines,customerId)}',s)
 def test_boundary_and_revocation_share_repository_monitor(self):
  s=(K/'SecurityRepository.kt').read_text()
  self.assertIn('SessionTransactionBoundary(this)',s)
  for method in ['setAccess','setEnabled','saveRole','changePassword','lockAll']:
   self.assertIn('@Synchronized fun '+method,s)
 def test_ui_lock_denies_new_commands_without_waiting(self):
  s=(K/'SecurityViewModel.kt').read_text().split('fun lock()',1)[1].split('fun refresh',1)[0]
  self.assertLess(s.index('activeToken=null'),s.index('worker.execute'))
  self.assertIn('check(security.isSessionActive(session.token))',(K/'MainActivity.kt').read_text())
 def test_no_password_material_in_structured_audit(self):
  s=(K/'SecurityRepository.kt').read_text()
  import re
  for field in re.findall(r'json\("([^"]+)"',s):
   self.assertNotIn(field,['password','salt','verifier','token'])
 def test_access_migration_is_explicit_and_non_destructive(self):
  s=(K/'SecurityRepository.kt').read_text()
  self.assertIn('EncryptedOpenHelper(context,name,7)',s)
  self.assertIn('oldVersion in 1..6 && newVersion==7',s)
  sql=(ROOT/'android-client/app/src/main/assets/access_migration_1_2.sql').read_text().upper()
  self.assertNotIn('DROP ',sql);self.assertNotIn('DELETE ',sql)
if __name__=='__main__':unittest.main()
