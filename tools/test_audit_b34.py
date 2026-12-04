"""Production SQL, Java and integration contracts. Not an Android compilation."""
from pathlib import Path
import unittest,sqlite3,re,json,subprocess,tempfile,hashlib,base64,xml.etree.ElementTree as ET
R=Path(__file__).resolve().parents[1];K=R/'android-client/app/src/main/java/cm/multicommerce/client';A=R/'android-client/app/src/main/assets'
S=(K/'LocalCommerce.kt').read_text();FILES=re.findall(r'"([\w_]+\.sql)"',S.split('override fun onCreate',1)[1].split('override fun onUpgrade',1)[0])
SQL={n:[l for l in (A/n).read_text().splitlines() if l.strip() and not l.startswith(('--','PRAGMA'))] for n in FILES}
def schema(db,files=FILES):
 for n in files:
  for l in SQL[n]:db.execute(l)
def base():
 db=sqlite3.connect(':memory:');schema(db)
 db.execute("INSERT INTO operations VALUES('op','shop','actor','device','fp','{}','at')")
 db.execute("INSERT INTO cash_sessions VALUES('session','shop','actor','device',10000,'op','at')")
 db.execute("INSERT INTO cost_sources VALUES('shop','source','source','OPERATING','Loyer',1000,'2026-01-01','2026-01-31','ref','actor','at','Test','ACTUAL')")
 db.execute("INSERT INTO operating_rules VALUES('shop','rule','Loyer','Loyer',1000,'MONTHLY','2026-01-31','STORE',1,0,'actor','at')")
 db.execute("INSERT INTO operating_expenses VALUES('shop','expense','rule','2026-01-31','Loyer',1000,'2026-01-01','2026-01-31','source','ref','actor','at','op')")
 db.commit();return db
BASE=base()
class SqlChecks(unittest.TestCase):
 def setUp(self):self.db=sqlite3.connect(':memory:');BASE.backup(self.db);self.db.execute('PRAGMA foreign_keys=ON')
 def tearDown(self):self.db.close()
 def pay(self,id='pay',amount=100,method='CASH',store='shop',expense='expense'):
  self.db.execute('INSERT INTO operating_payments VALUES(?,?,?,?,?,?,?,?,?)',(store,id,expense,amount,method,'2026-01-31','actor','at','op'))
 def test_fresh_schema(self):self.assertEqual([],self.db.execute('PRAGMA foreign_key_check').fetchall())
 def test_migration_repeatable(self):schema(self.db,['governance_b34_schema.sql']);self.assertEqual(1,self.db.execute('SELECT count(*) FROM operating_expenses').fetchone()[0])
 def test_migration_preserves_b12(self):
  db=sqlite3.connect(':memory:');schema(db,[n for n in FILES if n!='governance_b34_schema.sql'])
  db.execute("INSERT INTO supply_journey_drafts VALUES('shop','actor','DIRECT','draft','{}','at')");before=db.execute('SELECT * FROM supply_journey_drafts').fetchall();schema(db,['governance_b34_schema.sql']);self.assertEqual(before,db.execute('SELECT * FROM supply_journey_drafts').fetchall());db.close()
 def test_partial_payment(self):self.pay(amount=400);self.assertEqual(400,self.db.execute('SELECT SUM(amount) FROM operating_payments').fetchone()[0])
 def test_two_payments_exact(self):self.pay(amount=400);self.pay(id='pay2',amount=600);self.assertEqual(1000,self.db.execute('SELECT SUM(amount) FROM operating_payments').fetchone()[0])
 def test_overpayment(self):
  self.pay(amount=900)
  with self.assertRaisesRegex(sqlite3.IntegrityError,'EXPENSE_PAYMENT_EXCEEDED'):self.pay(id='pay2',amount=101)
 def test_zero_payment(self):
  with self.assertRaises(sqlite3.IntegrityError):self.pay(amount=0)
 def test_negative_payment(self):
  with self.assertRaises(sqlite3.IntegrityError):self.pay(amount=-1)
 def test_bad_method(self):
  with self.assertRaises(sqlite3.IntegrityError):self.pay(method='CRYPTO')
 def test_four_methods(self):
  for m in ['CASH','MOBILE_MONEY','CARD','BANK']:self.pay(id=m,method=m,amount=1)
  self.assertEqual(4,self.db.execute('SELECT count(*) FROM operating_payments').fetchone()[0])
 def test_store_scope(self):
  with self.assertRaises(sqlite3.IntegrityError):self.pay(store='other')
 def test_unknown_expense(self):
  with self.assertRaises(sqlite3.IntegrityError):self.pay(expense='missing')
 def test_void_payment_denied(self):
  self.db.execute("INSERT INTO operating_voids VALUES('shop','expense','actor','at','Test','op')")
  with self.assertRaises(sqlite3.IntegrityError):self.pay()
 def test_duplicate_occurrence(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO operating_expenses VALUES('shop','duplicate','rule','2026-01-31','Loyer',1000,'2026-01-01','2026-01-31','source','ref','actor','at','op')")
 def test_payment_rollback(self):
  self.db.execute('SAVEPOINT business');self.pay();self.db.execute('ROLLBACK TO business');self.db.execute('RELEASE business');self.assertEqual(0,self.db.execute('SELECT count(*) FROM operating_payments').fetchone()[0])
 def test_rule_is_not_a_cash_payment(self):self.assertEqual(0,self.db.execute('SELECT count(*) FROM treasury_entries').fetchone()[0])
 def test_expense_counted_once(self):self.pay(amount=400);self.pay(id='pay2',amount=600);self.assertEqual(1000,self.db.execute("SELECT SUM(amount) FROM cost_sources WHERE nature='ACTUAL'").fetchone()[0])
 def test_immutable_expense(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('UPDATE operating_expenses SET amount=1')
 def test_immutable_payment(self):
  self.pay()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('DELETE FROM operating_payments')
 def test_bad_cadence(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE operating_rules SET cadence='DAILY'")
 def test_bad_scope(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE operating_rules SET scope='GLOBAL'")
 def test_reference_scoped(self):
  for store in ['shop','other']:self.db.execute('INSERT INTO reference_choices VALUES(?,?,?,?,?,?,?,?)',(store,'FORMAT','','Sac',1,0,'actor','at'))
  self.assertEqual(1,self.db.execute("SELECT count(*) FROM reference_choices WHERE store='shop'").fetchone()[0])
 def test_reference_bad_kind(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO reference_choices VALUES('shop','BOGUS','','Sac',1,0,'actor','at')")
 def test_reference_archive_retains_identity(self):
  self.db.execute("INSERT INTO reference_choices VALUES('shop','FORMAT','','Sac',1,0,'actor','at')");self.db.execute("UPDATE reference_choices SET active=0,revision=revision+1");self.assertEqual(('Sac',0,1),self.db.execute('SELECT value,active,revision FROM reference_choices').fetchone())
 def document(self,id='doc',size=100,mime='application/pdf'):
  self.db.execute('INSERT INTO binary_documents VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)',('shop',id,'EXPENSE','expense','','invoice.pdf',mime,size,'a'*64,'','actor','at','op'))
 def test_document_metadata(self):self.document();self.assertEqual(100,self.db.execute('SELECT size FROM binary_documents').fetchone()[0])
 def test_document_size_cap(self):
  with self.assertRaises(sqlite3.IntegrityError):self.document(size=8388609)
 def test_document_empty(self):
  with self.assertRaises(sqlite3.IntegrityError):self.document(size=0)
 def test_document_bad_type(self):
  with self.assertRaises(sqlite3.IntegrityError):self.document(mime='application/x-executable')
 def test_document_chunk_cap(self):
  self.document()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('INSERT INTO binary_document_chunks VALUES(?,?,?,?)',('shop','doc',0,'x'*65537))
 def test_document_chunk_roundtrip(self):
  payload=b'%PDF-1.7\n'+bytes(range(256))*1000+b'\n%%EOF';self.document(size=len(payload))
  for part,offset in enumerate(range(0,len(payload),49152)):self.db.execute('INSERT INTO binary_document_chunks VALUES(?,?,?,?)',('shop','doc',part,base64.b64encode(payload[offset:offset+49152]).decode()))
  restored=b''.join(base64.b64decode(r[0]) for r in self.db.execute("SELECT payload FROM binary_document_chunks WHERE store='shop' AND document='doc' ORDER BY part"));self.assertEqual(payload,restored)
 def test_document_immutable(self):
  self.document()
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute('DELETE FROM binary_documents')
 def test_chunk_immutable(self):
  self.document();self.db.execute("INSERT INTO binary_document_chunks VALUES('shop','doc',0,'YWJj')")
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("UPDATE binary_document_chunks SET payload='ZA=='")
 def test_document_void_is_auditable(self):
  self.document();self.db.execute("INSERT INTO binary_document_voids VALUES('shop','doc','actor','at','Test','op')");self.assertEqual(1,self.db.execute('SELECT count(*) FROM binary_documents').fetchone()[0])
 def test_profile_model_enum(self):
  with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO invoice_profiles VALUES('shop','BOGUS','{}',0,0,'actor','at')")
 def test_profile_store_isolation(self):
  for store in ['shop','other']:self.db.execute('INSERT INTO invoice_profiles VALUES(?,?,?,?,?,?,?)',(store,'CLASSIQUE','{}',1,0,'actor','at'))
  self.assertEqual(1,self.db.execute("SELECT count(*) FROM invoice_profiles WHERE store='shop'").fetchone()[0])
 def test_all_literal_sql_prepares(self):
  tested=0
  for sql in set(re.findall(r'(?:rows|one|write|scalar|array)\("([^"\n]+)"',S)):
   if '$' in sql:continue
   with self.subTest(sql=sql):self.db.execute('EXPLAIN '+sql,[None]*sql.count('?'));tested+=1
  self.assertGreaterEqual(tested,490)
class IntegrationChecks(unittest.TestCase):
 def test_new_mutations_transactional(self):
  from command_integrity import commands
  methods=commands(S)
  for n in ['saveOperatingRule','recordOperatingExpense','payOperatingExpense','voidOperatingExpense','saveInvoiceProfile','unlockInvoiceProfile','attachDocument','detachDocument','saveReferenceChoice']:self.assertIn('return command(',methods[n],n)
 def test_expense_atomic(self):
  s=S.split('@Synchronized fun recordOperatingExpense',1)[1].split('@Synchronized fun payOperatingExpense',1)[0]
  for term in ['INSERT INTO cost_sources','"ACTUAL"','INSERT INTO operating_expenses','expensePayment(op,at']:self.assertIn(term,s)
 def test_payment_no_second_cost_source(self):
  s=S.split('@Synchronized fun payOperatingExpense',1)[1].split('@Synchronized fun voidOperatingExpense',1)[0];self.assertNotIn('INSERT INTO cost_sources',s)
 def test_void_uses_reversal_not_delete(self):
  s=S.split('@Synchronized fun voidOperatingExpense',1)[1].split('@Synchronized fun operatingView',1)[0]
  for term in ['auth("credit.approve")','INSERT INTO cost_source_voids','OPERATING_REFUND','INSERT INTO operating_voids','cost_company_shares']:self.assertIn(term,s)
  self.assertNotIn('DELETE FROM',s)
 def test_generic_void_cannot_bypass_expense(self):self.assertIn('EXPENSE_USE_DEDICATED_VOID',S)
 def test_profile_lock_and_revision(self):
  s=S.split('@Synchronized fun saveInvoiceProfile',1)[1].split('private fun documentPermission',1)[0]
  for term in ['INVOICE_PROFILE_LOCKED','INVOICE_PROFILE_REVISION','actor.role=="OWNER"','INVOICE_PROFILE_UNLOCKED']:self.assertIn(term,s)
 def test_sale_snapshots_only_locked_profile(self):self.assertIn('SELECT template,profile,revision FROM invoice_profiles WHERE store=? AND locked=1',S);self.assertIn('snap.put("invoiceTemplate"',S);self.assertIn('"invoiceProfileRevision"',S)
 def test_renderers_use_snapshot_template(self):
  for n in ['InvoiceScreens.kt','InvoicePdf.kt']:self.assertIn('doc.templateName',(K/n).read_text())
 def test_document_scope_signature_and_hash(self):
  for term in ['GovernancePolicy.document(bytes,mime)','documentTarget(entity,target,subId)','DOCUMENT_HASH_MISMATCH','DOCUMENT_ID','INSERT INTO binary_document_chunks']:self.assertIn(term,S)
 def test_no_external_uri_as_document_storage(self):self.assertNotIn('takePersistableUriPermission',(K/'DocumentAttachments.kt').read_text());self.assertIn('openInputStream',(K/'DocumentAttachments.kt').read_text())
 def test_document_wired_to_hosts(self):self.assertIn('DocumentAttachmentsPanel(commerce,entity,entityId,subId,canAttach)',(K/'PhotoComponents.kt').read_text());self.assertIn('DocumentAttachmentsPanel(commerce,"EXPENSE"',(K/'GovernanceScreens.kt').read_text())
 def test_reference_consumers(self):
  self.assertIn('ReferenceCatalogPanel(commerce)',(K/'CatalogScreens.kt').read_text());self.assertIn('extraFormats=view.catalogRows("referenceChoices")',(K/'SupplyJourney.kt').read_text());self.assertIn('val refs=rememberReferenceChoices(commerce)',(K/'ProductQuickJourney.kt').read_text())
 def test_iso_runtime_sets(self):s=(K/'CountryPresets.kt').read_text();self.assertIn('Locale.getISOCountries()',s);self.assertIn('Currency.getAvailableCurrencies()',s);self.assertIn('CurrencyInfo("", "À choisir", "")',s)
 def test_language_not_ledger(self):s=(K/'AppLanguage.kt').read_text();self.assertIn('app_language',s);self.assertNotIn('LocaleSettingsHolder.apply',s);self.assertNotIn('updateLocale',s)
 def test_resource_parity_and_references(self):
  res=R/'android-client/app/src/main/res';fr={n.attrib['name'] for n in ET.parse(res/'values/strings_b34.xml').getroot()};en={n.attrib['name'] for n in ET.parse(res/'values-en/strings_b34.xml').getroot()};self.assertEqual(fr,en)
  for p in K.glob('*.kt'):
   for name in re.findall(r'R.string.(ui_[a-f0-9]+)',p.read_text()):self.assertIn(name,fr)
 def test_translation_coverage_honest(self):
  c=json.loads((R/'evidence/AUDIT-B34/i18n_coverage.json').read_text());self.assertGreater(c['english_translated'],100);self.assertGreater(c['fallback_french'],0);self.assertEqual(c['resource_entries'],c['english_translated']+c['fallback_french'])
 def test_lexical_all_kotlin(self):
  from check_c6_delimiters import check
  for p in (R/'android-client').rglob('*.kt'):
   with self.subTest(file=p.name):self.assertTrue(check(p.read_text()))
 def test_active_schema_v25(self):self.assertIn('EncryptedOpenHelper(ctx,name,25)',S);self.assertIn('oldVersion in 1..24 && newVersion==25',S)
 def test_reports_distinguish_partial_periods(self):self.assertIn('operatingPartialPeriods',S);self.assertIn('salesLessOperatingBeforeGoods',S)
class ProductionJavaChecks(unittest.TestCase):
 def test_governance_policy(self):
  with tempfile.TemporaryDirectory() as d:
   p=Path(d)/'B34Checks.java';p.write_text('''import cm.multicommerce.client.*;import java.time.*;import java.nio.charset.*;
public class B34Checks {
 static int n=0;static void ok(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 static void denied(Runnable r){boolean bad=false;try{r.run();}catch(IllegalArgumentException e){bad=true;}ok(bad);}
 public static void main(String[] args){
  ok(GovernancePolicy.dueDates("2024-01-31","MONTHLY","2024-03-31").toString().equals("[2024-01-31, 2024-02-29, 2024-03-31]"));
  ok(GovernancePolicy.dueDates("2024-02-29","YEARLY","2028-02-29").get(4).equals("2028-02-29"));
  ok(GovernancePolicy.dueDates("2026-01-01","ONCE","2026-12-31").size()==1);
  ok(GovernancePolicy.dueDates("2027-01-01","MONTHLY","2026-12-31").isEmpty());
  for(int year=2000;year<2030;year++)for(int month=1;month<=12;month++){LocalDate first=LocalDate.of(year,month,1).withDayOfMonth(LocalDate.of(year,month,1).lengthOfMonth());for(int i=0;i<24;i++)ok(GovernancePolicy.occurrence(first.toString(),"MONTHLY",first.plusMonths(i).toString()));}
  ok(!GovernancePolicy.occurrence("2026-01-31","MONTHLY","2026-03-28"));
  ok(GovernancePolicy.occurrence("2026-01-31","QUARTERLY","2026-04-30"));
  denied(()->GovernancePolicy.months("DAILY"));denied(()->GovernancePolicy.dueDates("1900-01-01","MONTHLY","2026-01-01"));
  ok(GovernancePolicy.label("  Loyer  ").equals("Loyer"));denied(()->GovernancePolicy.label(""));denied(()->GovernancePolicy.label("a\\nb"));
  ok(!GovernancePolicy.filename("../../invoice","application/pdf").contains("/"));ok(GovernancePolicy.filename("invoice","application/pdf").endsWith(".pdf"));
  GovernancePolicy.document("%PDF-1.7\\n1 0 obj\\nendobj\\n%%EOF".getBytes(StandardCharsets.US_ASCII),"application/pdf");n++;
  GovernancePolicy.document("Électricité".getBytes(StandardCharsets.UTF_8),"text/plain");n++;
  GovernancePolicy.document("a,b\\n1,2".getBytes(StandardCharsets.UTF_8),"text/csv");n++;
  denied(()->GovernancePolicy.document(new byte[0],"application/pdf"));denied(()->GovernancePolicy.document(new byte[8388609],"application/pdf"));
  denied(()->GovernancePolicy.document("not a pdf document".getBytes(StandardCharsets.UTF_8),"application/pdf"));
  denied(()->GovernancePolicy.document(new byte[]{(byte)0xff},"text/plain"));denied(()->GovernancePolicy.document(new byte[]{0},"text/plain"));denied(()->GovernancePolicy.document(new byte[]{1},"application/x-executable"));
  System.out.println("PASS "+n+" production governance assertions");
 }
}''')
   build=subprocess.run(['javac','--release','17','-d',d,str(K/'GovernancePolicy.java'),str(p)],capture_output=True,text=True,timeout=40);self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',d,'B34Checks'],capture_output=True,text=True,timeout=20);self.assertEqual(0,run.returncode,run.stdout+run.stderr);print(run.stdout.strip())
if __name__=='__main__':unittest.main()
