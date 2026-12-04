"""Production SQL/Java and source integration checks. Not an Android compilation."""
from pathlib import Path
import unittest,sqlite3,re,subprocess,tempfile
R=Path(__file__).resolve().parents[1];K=R/'android-client/app/src/main/java/cm/multicommerce/client';A=R/'android-client/app/src/main/assets'
S=(K/'LocalCommerce.kt').read_text()
FILES=re.findall(r'"([\w_]+\.sql)"',S.split('override fun onCreate',1)[1].split('override fun onUpgrade',1)[0])
SQL={n:[l for l in (A/n).read_text().splitlines() if l.strip() and not l.startswith(('--','PRAGMA'))] for n in FILES}
def schema(db,files=FILES):
 for n in files:
  for l in SQL[n]:db.execute(l)
def base():
 db=sqlite3.connect(':memory:');schema(db)
 db.execute("INSERT INTO operations VALUES('op','shop','actor','device','fp','{}','at')")
 db.execute("INSERT INTO cash_sessions VALUES('session','shop','actor','device',10000,'op','at')")
 db.execute("INSERT INTO commercial_cash VALUES('old','shop','session','CASH',500,'FUND','old','actor','at','Opening adjustment','op')")
 db.commit();return db
BASE=base()
class SqlChecks(unittest.TestCase):
 def setUp(self):self.db=sqlite3.connect(':memory:');BASE.backup(self.db);self.db.execute('PRAGMA foreign_keys=ON')
 def tearDown(self):self.db.close()
 def entry(self,id='new',method='CASH',amount=-200,kind='SUPPLIER_PAYMENT',ref='pay',store='shop',actor='actor',session='session'):
  self.db.execute('INSERT INTO treasury_entries VALUES(?,?,?,?,?,?,?,?,?,?,?)',(id,store,session,method,amount,kind,ref,actor,'now','Test reason','op'))
 def test_fresh_schema(self):self.assertEqual([],self.db.execute('PRAGMA foreign_key_check').fetchall())
 def test_v20_upgrade_preserves_history(self):
  db=sqlite3.connect(':memory:');schema(db,[n for n in FILES if n!='integrity_b12_schema.sql'])
  db.execute("INSERT INTO operations VALUES('op','shop','actor','device','fp','{}','at')");db.execute("INSERT INTO cash_sessions VALUES('s','shop','actor','device',0,'op','at')");db.execute("INSERT INTO commercial_cash VALUES('old','shop','s','CASH',1,'FUND','ref','actor','at','Reason','op')")
  before=db.execute('SELECT * FROM commercial_cash').fetchall();schema(db,['integrity_b12_schema.sql']);self.assertEqual(before,db.execute('SELECT * FROM commercial_cash').fetchall());db.close()
 def test_migration_repeatable(self):schema(self.db,['integrity_b12_schema.sql']);self.assertEqual(1,self.db.execute('SELECT count(*) FROM all_commercial_cash').fetchone()[0])
 def test_sum_once(self):self.entry();self.assertEqual(300,self.db.execute("SELECT SUM(amount) FROM all_commercial_cash WHERE session='session' AND method='CASH'").fetchone()[0])
 def test_bank(self):self.entry(method='BANK',amount=800);self.assertEqual(800,self.db.execute("SELECT SUM(amount) FROM all_commercial_cash WHERE method='BANK'").fetchone()[0])
 def test_four_methods(self):
  for m in ['CASH','MOBILE_MONEY','CARD','BANK']:self.entry(id=m,method=m,ref=m,amount=1)
  self.assertEqual(4,self.db.execute('SELECT count(*) FROM treasury_entries').fetchone()[0])
 def test_unknown_method(self):
  with self.assertRaises(sqlite3.IntegrityError):self.entry(method='CRYPTO')
 def test_zero(self):
  with self.assertRaises(sqlite3.IntegrityError):self.entry(amount=0)
 def test_extreme(self):
  with self.assertRaises(sqlite3.IntegrityError):self.entry(amount=1000000000001)
 def test_duplicate_reference(self):
  self.entry()
  with self.assertRaises(sqlite3.IntegrityError):self.entry(id='duplicate')
 def test_store_scope(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CASH_SCOPE'):self.entry(store='other')
 def test_actor_scope(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CASH_SCOPE'):self.entry(actor='other')
 def test_closed_session(self):
  self.db.execute("INSERT INTO cash_closures VALUES('close','session','op','{}','{}','{}','Test','at')")
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CASH_SCOPE'):self.entry()
 def test_missing_session(self):
  with self.assertRaisesRegex(sqlite3.IntegrityError,'COMMERCIAL_CASH_SCOPE'):self.entry(session='missing')
 def test_immutable_update(self):
  self.entry()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE_VALIDATED_DATA'):self.db.execute('UPDATE treasury_entries SET amount=1')
 def test_immutable_delete(self):
  self.entry()
  with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE_VALIDATED_DATA'):self.db.execute('DELETE FROM treasury_entries')
 def test_original_immutable(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('DELETE FROM commercial_cash')
 def test_rollback(self):
  self.db.execute('SAVEPOINT business');self.entry();self.db.execute('ROLLBACK TO business');self.db.execute('RELEASE business');self.assertEqual(0,self.db.execute('SELECT count(*) FROM treasury_entries').fetchone()[0])
 def test_view_order(self):self.entry();self.assertEqual(2,len(self.db.execute('SELECT * FROM all_commercial_cash WHERE store=? ORDER BY at DESC,id DESC',('shop',)).fetchall()))
 def test_production_sql_prepares(self):
  selected=[q for q in set(re.findall(r'"((?:SELECT|INSERT|DELETE|UPDATE)[^"\n]+)"',S)) if any(n in q for n in ['treasury_entries','all_commercial_cash','supply_journey_drafts','retired_supply_drafts']) and '$' not in q]
  self.assertGreaterEqual(len(selected),10)
  for q in selected:
   with self.subTest(sql=q):self.db.execute('EXPLAIN '+q,[None]*q.count('?')).fetchall()
 def draft(self,store='shop',actor='actor',kind='DIRECT',op='draft',payload='{}'):
  self.db.execute('INSERT OR REPLACE INTO supply_journey_drafts VALUES(?,?,?,?,?,?)',(store,actor,kind,op,payload,'at'))
 def test_draft_update(self):self.draft();self.draft(payload='{"changed":true}');self.assertEqual(1,self.db.execute('SELECT count(*) FROM supply_journey_drafts').fetchone()[0])
 def test_draft_kind_isolation(self):self.draft();self.draft(kind='ORDER');self.assertEqual(2,self.db.execute('SELECT count(*) FROM supply_journey_drafts').fetchone()[0])
 def test_draft_actor_isolation(self):self.draft();self.draft(actor='other');self.assertEqual(1,self.db.execute('SELECT count(*) FROM supply_journey_drafts WHERE store=? AND actor=?',('shop','actor')).fetchone()[0])
 def test_draft_store_isolation(self):self.draft();self.draft(store='other');self.assertEqual(1,self.db.execute('SELECT count(*) FROM supply_journey_drafts WHERE store=? AND actor=?',('shop','actor')).fetchone()[0])
 def test_draft_bad_kind(self):
  with self.assertRaises(sqlite3.IntegrityError):self.draft(kind='SALE')
 def test_draft_oversize(self):
  with self.assertRaises(sqlite3.IntegrityError):self.draft(payload='x'*250001)
 def test_draft_no_financial_effect(self):
  tables=['movements','treasury_entries','supplier_account_entries'];before=[self.db.execute('SELECT count(*) FROM '+t).fetchone()[0] for t in tables];self.draft();self.assertEqual(before,[self.db.execute('SELECT count(*) FROM '+t).fetchone()[0] for t in tables])
 def test_draft_delete_scoped(self):
  self.draft();self.draft(actor='other');self.db.execute('DELETE FROM supply_journey_drafts WHERE store=? AND actor=? AND kind=? AND operation=?',('shop','actor','DIRECT','draft'));self.assertEqual('other',self.db.execute('SELECT actor FROM supply_journey_drafts').fetchone()[0])
 def test_tombstone(self):self.db.execute('INSERT INTO retired_supply_drafts VALUES(?,?,?)',('shop','actor','draft'));self.assertIsNotNone(self.db.execute('SELECT operation FROM retired_supply_drafts WHERE store=? AND actor=? AND operation=?',('shop','actor','draft')).fetchone())
class IntegrationChecks(unittest.TestCase):
 def test_atomic_payment_and_draft_delete(self):
  s=S.split('@Synchronized fun saveSupplyJourney',1)[1].split('@Synchronized fun addCustomer',1)[0]
  for term in ['return command("buy.write",op,payload)','postSupplierFunding(op,at,method,paid,payment,reason,fundingSource)','DELETE FROM supply_journey_drafts']:self.assertIn(term,s)
 def test_advances(self):
  s=S.split('@Synchronized fun supplierAccountMove',1)[1].split('@Synchronized fun reconcileSupplyPayment',1)[0];self.assertNotIn('amount<=before',s);self.assertIn('FinancialIntegrity.supplierSigned(kind,amount)',s);self.assertIn('amount<=-before',s)
 def test_reconciliation_guards(self):
  s=S.split('@Synchronized fun reconcileSupplyPayment',1)[1].split('@Synchronized fun saveWholesaleTier',1)[0]
  for term in ['auth("credit.approve")','auth("cash.read")','SUPPLY_PAYMENT_ALREADY_LINKED','SUPPLY_PAYMENT_PROOF_MISSING','SUPPLY_PAYMENT_PROOF_MISMATCH','SUPPLY_PAYMENT_RECONCILED']:self.assertIn(term,s)
  self.assertNotIn('INSERT INTO supplier_account_entries',s);self.assertNotIn('UPDATE cash_closures',s)
 def test_currency_frozen(self):self.assertIn('"currencyCode" to LocaleSettingsHolder.currencyCode',S);self.assertIn('"currencySymbol" to LocaleSettingsHolder.currencySymbol',S)
 def test_renderers_use_document_currency(self):
  for n in ['InvoiceTemplates.kt','InvoiceScreens.kt','InvoicePdf.kt']:s=(K/n).read_text();self.assertNotIn('moneyText(',s);self.assertIn('doc.money(',s)
 def test_legacy_not_guessed(self):s=(K/'InvoiceTemplates.kt').read_text();self.assertIn('devise historique non renseignée',s);self.assertIn('invoice.optString("currencyCode")',s)
 def test_currency_guard(self):self.assertIn('FinancialIntegrity.sameCurrency',(K/'SecurityRepository.kt').read_text())
 def test_supplier_single_request(self):
  s=(K/'CommercialScreens.kt').read_text().split('@Composable fun SuppliersScreen',1)[1];self.assertIn('CommerceQuery.SupplierWorkspace',s);self.assertNotIn('commerce.read(CommerceQuery.Catalog,',s)
 def test_read_queue(self):
  s=(K/'CommerceViewModel.kt').read_text()
  for t in ['queuedReads.addLast {read(request,onSuccess,onFailure)}','READ_QUEUE_FULL','finally {drainReads()}','queuedReads.clear()']:self.assertIn(t,s)
 def test_customer_cart_guard(self):
  s=(K/'CommercialScreens.kt').read_text();self.assertIn('selectedCustomer.value=cid',s);self.assertIn('cart.value.isNotEmpty()',s);self.assertIn('"sale.validate" in rights',s)
 def test_supplier_context(self):s=(K/'CommercialScreens.kt').read_text();self.assertIn('supplier=selected.getString("id")',s);self.assertIn('"receive.validate" in rights',s)
 def test_product_lot_context(self):s=(K/'CatalogScreens.kt').read_text();self.assertIn('openSupply(false,product=sku)',s);self.assertIn('openSupply(false,lot=activeLot.getString("id"))',s)
 def test_no_draft_overwrite(self):self.assertIn('if(existing!=null)draftConflict=context else beginContext(context)',(K/'CatalogScreens.kt').read_text())
 def test_draft_roundtrip_fields(self):
  s=(K/'SupplyJourneyState.kt').read_text()
  for key in ['operation','order','newLot','supplier','currency','paid','method','selectedLot','lines','parts','fees','amount','received','accepted','refused','pending','returnPage']:self.assertGreaterEqual(s.count('"'+key+'"'),2,key)
 def test_draft_rate_recheck(self):s=(K/'SupplyJourneyState.kt').read_text();self.assertIn('Vérifiez le taux de change',s);self.assertNotIn('d.quote=',s)
 def test_draft_session_guard(self):
  s=S.split('@Synchronized fun saveSupplyDraft',1)[1].split('@Synchronized fun saveSupplyJourney',1)[0]
  for term in ['auth("buy.write")','inSessionTransaction','actor.store,actor.id','retired_supply_drafts','SELECT id FROM operations']:self.assertIn(term,s)
 def test_bank_checkout_close(self):self.assertIn('"BANK" to parseMoney(draft.bank)',(K/'CommercialCheckoutDialog.kt').read_text());self.assertIn('"BANK" to bank',S)
 def test_active_schema_v25(self):self.assertIn('EncryptedOpenHelper(ctx,name,25)',S);self.assertIn('oldVersion in 1..24 && newVersion==25',S)
 def test_delimiters(self):
  from check_c6_delimiters import check
  for p in K.glob('*.kt'):
   with self.subTest(file=p.name):self.assertTrue(check(p.read_text()))
class ProductionJavaChecks(unittest.TestCase):
 def test_financial_policy(self):
  with tempfile.TemporaryDirectory() as d:
   p=Path(d)/'B12Checks.java';p.write_text('''import cm.multicommerce.client.*;
public class B12Checks {
 static int n=0;static void ok(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 static void denied(Runnable r){boolean bad=false;try{r.run();}catch(IllegalArgumentException e){bad=true;}ok(bad);}
 public static void main(String[] args){
  for(String m:new String[]{"CASH","MOBILE_MONEY","CARD","BANK"})ok(FinancialIntegrity.paymentMethod(m));
  ok(!FinancialIntegrity.paymentMethod(null));ok(!FinancialIntegrity.paymentMethod("CRYPTO"));
  for(long a:new long[]{1,100,1000000000000L}){ok(FinancialIntegrity.supplierSigned("PAYMENT",a)==-a);ok(FinancialIntegrity.supplierSigned("CREDIT",a)==-a);ok(FinancialIntegrity.supplierSigned("REFUND",a)==a);ok(FinancialIntegrity.supplierSigned("INVOICE",a)==a);ok(FinancialIntegrity.supplierSigned("ADJUSTMENT",a)==a);}
  denied(()->FinancialIntegrity.supplierSigned("PAYMENT",0));denied(()->FinancialIntegrity.supplierSigned("PAYMENT",-1));denied(()->FinancialIntegrity.supplierSigned("PAYMENT",1000000000001L));denied(()->FinancialIntegrity.supplierSigned("BOGUS",1));
  FinancialIntegrity.sameCurrency("XAF","XAF");n++;denied(()->FinancialIntegrity.sameCurrency("XAF","EUR"));denied(()->FinancialIntegrity.sameCurrency(null,"XAF"));
  AccessRequestGate g=new AccessRequestGate();long first=g.begin();ok(first>0);ok(g.begin()==-1);ok(g.finish(first));long next=g.begin();ok(next>first);g.close();ok(!g.finish(next));ok(g.begin()==-1);
  System.out.println("PASS "+n+" production Java assertions");
 }
}''')
   build=subprocess.run(['javac','--release','17','-d',d,str(K/'FinancialIntegrity.java'),str(K/'AccessRequestGate.java'),str(p)],capture_output=True,text=True,timeout=45);self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',d,'B12Checks'],capture_output=True,text=True,timeout=20);self.assertEqual(0,run.returncode,run.stdout+run.stderr);print(run.stdout.strip())
if __name__=='__main__':unittest.main()
