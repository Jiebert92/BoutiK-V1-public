from pathlib import Path
import unittest
from command_integrity import ORIGIN_GUARD
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class AccessWiringTests(unittest.TestCase):
 def test_live_session_guard_is_required_in_production(self):
  s=(K/'LocalCommerce.kt').read_text()
  self.assertIn('(authorizer!=null && transactionBoundary!=null) || (debug && name!="commerce-risk-02.db")',s)
  self.assertIn('authorizer?.invoke(p)',s)
 def test_main_binds_live_token_to_commerce(self):
  s=(K/'MainActivity.kt').read_text()
  self.assertIn('security.repository.authorize(session.token,session.store.id,permission)',s)
  self.assertNotIn('"LOCAL_TEST_OWNER"',s)
 def test_product_guard_not_lost_by_hash_normalization(self):
  self.assertEqual(1,(K/'LocalCommerce.kt').read_text().count(ORIGIN_GUARD))
 def test_snapshot_uses_permission_scoped_lists(self):
  s=(K/'LocalCommerce.kt').read_text().split('fun snapshot()',1)[1].split('private fun customer',1)[0]
  for permission in ['stock.read','sale.read','audit.read','cash.read','accounts.read']:
   self.assertIn('allowed("'+permission+'")',s)
 def test_same_credential_check_on_sensitive_paths(self):
  s=(K/'SecurityRepository.kt').read_text()
  self.assertIn('verifyPassword(user,password,usePin)',s)
  self.assertIn('verifyPassword(user,current)',s)
  self.assertIn('verifyPassword(row("SELECT * FROM users WHERE id=?",t.user),ownerPassword)',s)
 def test_viewmodel_cancellation_and_secret_cleanup(self):
  s=(K/'SecurityViewModel.kt').read_text()
  self.assertIn('if(request<0) {cleanup();return}',s)
  self.assertIn('if(!gate.isCurrent(request)) {cleanup();return@execute}',s)
  self.assertIn('finally {cleanup()}',s)
  self.assertIn('if(gate.finish(request))',s)
 def test_role_editor_uses_selected_role_id(self):
  s=(K/'AccessScreens.kt').read_text()
  self.assertIn('repo.saveRole(token,roleId,n,permissions,why)',s)
  self.assertIn('editingRole=p.id',s)
 def test_reset_requires_owner_and_current_password(self):
  s=(K/'SecurityRepository.kt').read_text().split('fun resetUserPassword',1)[1].split('fun updateStore',1)[0]
  self.assertIn('owner(token,requireFresh=false)',s);self.assertIn('uid!=t.user',s)
  self.assertIn('verifyPassword(',s);self.assertIn('replacePassword(uid,temporary,true)',s)
if __name__=='__main__':unittest.main()
