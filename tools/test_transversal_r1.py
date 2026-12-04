from pathlib import Path
import unittest,sqlite3,re
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
A=ROOT/'android-client/app/src/main/assets'
class TransversalR1(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.execute('PRAGMA foreign_keys=ON')
  for n in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql','catalog_schema.sql','cost_schema.sql','transversal_v23_schema.sql']:self.db.executescript((A/n).read_text())
  self.db.execute("INSERT INTO lots VALUES('lot','store')")
 def tearDown(self):self.db.close()
 def charge(self,store='store',amount=100,basis='PURCHASE_VALUE'):
  self.db.execute('INSERT INTO lot_common_charges VALUES(?,?,?,?,?,?,0,?,?)',(store,'lot','c','Transport',amount,basis,'actor','2026-11-24'))
 def test_charge_persists(self):
  self.charge();self.assertEqual(100,self.db.execute('SELECT amount FROM lot_common_charges').fetchone()[0])
 def test_charge_scope(self):
  with self.assertRaises(sqlite3.IntegrityError):self.charge('other')
 def test_negative_charge(self):
  with self.assertRaises(sqlite3.IntegrityError):self.charge(amount=-1)
 def test_invalid_basis(self):
  with self.assertRaises(sqlite3.IntegrityError):self.charge(basis='INVALID')
 def test_zero_charge(self):self.charge(amount=0)
 def test_revision(self):
  self.charge();self.db.execute('UPDATE lot_common_charges SET amount=200,revision=revision+1');self.assertEqual((200,1),self.db.execute('SELECT amount,revision FROM lot_common_charges').fetchone())
 def test_scope_immutable(self):
  self.charge()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE lot_common_charges SET store='other'")
 def test_migration_additive(self):
  self.assertEqual([('lot','store')],self.db.execute('SELECT * FROM lots').fetchall())
  self.assertNotIn('DROP TABLE',(A/'transversal_v23_schema.sql').read_text())
 def test_five_sections(self):
  s=(K/'SupplyJourney.kt').read_text();self.assertEqual(['1','2','3','4','5'],re.findall(r'PurchaseSection\("([1-5])"',s));self.assertNotIn('when(d.page)',s)
 def test_password_system(self):self.assertIn('value.size in 6..128',(K/'AccessPolicy.kt').read_text())
 def test_no_idle_expiry(self):
  s=(K/'SessionLedger.java').read_text();self.assertNotIn('now-ticket.used>=IDLE_MS',s);self.assertIn('revision!=ticket.revision',s)
 def test_checkpoint_authenticated_scope(self):
  s=(K/'SupplyCheckpoint.kt').read_text();self.assertIn('cipher.updateAAD(scope(actor,kind)',s);self.assertIn('AES/GCM/NoPadding',s);self.assertIn('.commit()',s)
 def test_payment_final_amount(self):
  s=(K/'LocalCommerce.kt').read_text();self.assertIn('val paid=paidShopOverride?.let {bounded(it)}',s);self.assertIn('paymentQuote.target==quote.target',s)
 def test_allocation_voids_old_only(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun reallocateLotCommonCharges',1)[1].split('@Synchronized fun editPurchaseLot',1)[0]
  self.assertIn('lot_charge_sources',s);self.assertIn('INSERT INTO cost_source_voids',s);self.assertNotIn('DELETE FROM cost_',s)
 def test_manual_rate_priority(self):
  s=(K/'FxRates.kt').read_text().split('fun preferred',1)[1].split('fun saveManual',1)[0]
  self.assertLess(s.index('manual(context,scope,source,target)'),s.index('quote(context,source,target)'))
if __name__=='__main__':unittest.main()
