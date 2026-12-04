from pathlib import Path
import re
import sqlite3
import subprocess
import tempfile
import unittest
ROOT=Path(__file__).resolve().parents[1]
MAIN=ROOT/'android-client/app/src/main'
SRC=MAIN/'java/cm/multicommerce/client'

class B34Test(unittest.TestCase):
    def test_payment_split_real_jvm_code(self):
        with tempfile.TemporaryDirectory() as out:
            probe=Path(out)/'Probe.java'
            probe.write_text('''import cm.multicommerce.client.SupplierPaymentSplit;
public class Probe { public static void main(String[] args) {
  long[][] rows={{0,0,100,0},{40,40,60,0},{100,100,0,0},{150,100,0,50}};
  for(long[] row:rows){var d=SupplierPaymentSplit.of(100,row[0]);
    if(d.applied!=row[1]||d.due!=row[2]||d.advance!=row[3])throw new AssertionError();}
  try {SupplierPaymentSplit.of(100,-1);throw new AssertionError();}catch(IllegalArgumentException expected){}
}}''')
            subprocess.run(['javac','--release','17','-d',out,str(SRC/'SupplierPaymentSplit.java'),str(probe)],check=True,timeout=30)
            subprocess.run(['java','-cp',out,'Probe'],check=True,timeout=30)

    def test_fresh_schema_and_upgrade_preserve_history(self):
        repo=(SRC/'LocalCommerce.kt').read_text()
        base=re.search(r'listOf\(("schema.sql".+?)\)\.forEach',repo)[1]
        assets=re.findall(r'"([^\"]+\.sql)"',base)
        self.assertEqual('capital_v24_schema.sql',assets[assets.index('capital_v24_schema.sql')])
        self.assertIn('if(oldVersion<24)add("capital_v24_schema.sql")',repo)
        with sqlite3.connect(':memory:') as db:
            db.execute('PRAGMA foreign_keys=ON')
            for name in assets[:assets.index('capital_v24_schema.sql')]:db.executescript((MAIN/'assets'/name).read_text())
            db.execute('INSERT INTO operations VALUES(?,?,?,?,?,?,?)',('op','A','actor','device','fp','{}','2026-01-01'))
            db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',('legacy','op','actor','OWNER','device','A','2026-01-01','object','TEST','note','{}','{}'))
            db.executescript((MAIN/'assets'/assets[assets.index('capital_v24_schema.sql')]).read_text())
            self.assertEqual(('legacy',),db.execute('SELECT id FROM audit').fetchone())
            self.assertEqual([],db.execute('PRAGMA foreign_key_check').fetchall())

    def test_funding_isolation_immutability_and_no_overdraft(self):
        with sqlite3.connect(':memory:') as db:
            db.executescript((MAIN/'assets/capital_v24_schema.sql').read_text())
            def post(shop,op,kind,amount,method='CASH',reference=None):
                db.execute('INSERT INTO store_funding VALUES(?,?,?,?,?,?,?,?,?)',(shop,op,kind,method,amount,reference or op,'actor','2026-01-01','Test'))
            post('A','init','INITIAL',1000);post('B','init','INITIAL',200)
            post('A','open','CASH_OPENING',-100);post('A','payment','SUPPLIER_PAYMENT',-150)
            post('A','outside','EXTERNAL_PAYMENT',0);post('A','return','SUPPLIER_REFUND',50)
            for operation in (lambda:post('A','init2','INITIAL',10),lambda:post('B','payment','SUPPLIER_PAYMENT',-201),lambda:post('A','bank','SUPPLIER_PAYMENT',-1,'BANK'),lambda:post('A','payment','SUPPLIER_PAYMENT',-150),lambda: db.execute('DELETE FROM store_funding'),lambda: db.execute('UPDATE store_funding SET amount=10')):
                with self.assertRaises(sqlite3.IntegrityError):operation()
            self.assertEqual([('A',800),('B',200)],db.execute('SELECT store,SUM(amount) FROM store_funding GROUP BY store ORDER BY store').fetchall())

    def test_source_links_and_sales_protection(self):
        repo=(SRC/'LocalCommerce.kt').read_text(); ui=(SRC/'SupplyJourney.kt').read_text()
        purchase=repo.split('fun saveSupplyJourney(',1)[1].split('@Synchronized fun ',1)[0]
        self.assertIn('SupplierPaymentSplit.of(total,paid)',purchase)
        self.assertIn('postSupplierFunding',purchase)
        self.assertIn('fundingSource',purchase)
        self.assertNotIn('commercialCash(',purchase)
        self.assertNotIn('OVERPAYMENT',purchase)
        self.assertIn('OVERPAYMENT',repo.split('fun sale(',1)[1])
        self.assertNotIn('OVERPAYMENT',ui.split('fun validateAll()',1)[1].split('LaunchedEffect',1)[0])
        self.assertGreaterEqual(ui.count('ChargeEditor('),3)
        self.assertIn('ChargeEditor(', (SRC/'CostScreens.kt').read_text())
        self.assertIn('advancesPreserved',repo)
