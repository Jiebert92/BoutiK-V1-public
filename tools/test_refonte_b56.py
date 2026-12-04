import re
import sqlite3
import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
MAIN=ROOT/'android-client/app/src/main'
SRC=MAIN/'java/cm/multicommerce/client'
REPO=(SRC/'LocalCommerce.kt').read_text()

def query(prefix):
    return re.search(r'"('+re.escape(prefix)+r'[^"\n]*)"',REPO)[1]

class Refonte56(unittest.TestCase):
    def test_upgrade_v24_v25_prepares_real_dashboard_sql(self):
        names=re.findall(r'"([^"\n]+\.sql)"',re.search(r'listOf\(("schema.sql".+?)\)\.forEach',REPO)[1])
        self.assertEqual('sale_cost_v25_schema.sql',names[-1])
        self.assertIn('if(oldVersion<25)add("sale_cost_v25_schema.sql")',REPO)
        with sqlite3.connect(':memory:') as db:
            db.execute('PRAGMA foreign_keys=ON')
            for name in names[:-1]:db.executescript((MAIN/'assets'/name).read_text())
            db.execute('INSERT INTO store_funding VALUES(?,?,?,?,?,?,?,?,?)',('A','capital','INITIAL','CASH',100,'test','actor','2026-01-01','test'))
            db.executescript((MAIN/'assets'/names[-1]).read_text())
            self.assertEqual([],db.execute('PRAGMA foreign_key_check').fetchall())
            self.assertEqual((100,),db.execute('SELECT SUM(amount) FROM store_funding WHERE store=?',('A',)).fetchone())
            for prefix,args in [('SELECT l.qty,c.unit_numerator',('A','2026-01-01','A','2026-01-01')),('SELECT COALESCE(SUM(amount),0) FROM sale_credit_notes WHERE store=? AND substr',('A','2026-01-01')),('SELECT COALESCE(SUM(e.amount),0) FROM operating_expenses',('A','2026-01-01')),('INSERT INTO sale_line_cost_basis SELECT',('none','A','none'))]:
                db.execute(query(prefix),args).fetchall()

    def test_returns_recover_cost_only_when_resold_stock_available(self):
        with sqlite3.connect(':memory:') as db:
            db.executescript('''CREATE TABLE sale_lines(id,sale,qty);CREATE TABLE sales(id,op,store);CREATE TABLE operations(id,store,at);
            CREATE TABLE sale_returns(note,line,quantity,disposition);CREATE TABLE sale_credit_notes(id,store,at,amount);
            INSERT INTO sales VALUES('sale','op','A'),('foreign','opB','B');
            INSERT INTO operations VALUES('op','A','2026-01-01T12:00Z'),('opB','B','2026-01-01T12:00Z');
            INSERT INTO sale_lines VALUES('line','sale',2000),('foreign_line','foreign',1000);
            INSERT INTO sale_credit_notes VALUES('restock','A','2026-01-01',300),('hold','A','2026-01-01',300),('other','B','2026-01-01',900);
            INSERT INTO sale_returns VALUES('restock','line',1000,'AVAILABLE'),('hold','line',1000,'QUARANTINE'),('other','foreign_line',1000,'AVAILABLE');''')
            db.executescript((MAIN/'assets/sale_cost_v25_schema.sql').read_text())
            db.execute('INSERT INTO sale_line_cost_basis VALUES(?,?,?)',('line','200','1'))
            self.assertEqual([(2000,'200','1'),(-1000,'200','1')],db.execute(query('SELECT l.qty,c.unit_numerator'),('A','2026-01-01','A','2026-01-01')).fetchall())
            self.assertEqual((600,),db.execute(query('SELECT COALESCE(SUM(amount),0) FROM sale_credit_notes WHERE store=? AND substr'),('A','2026-01-01')).fetchone())
            for sql in ('UPDATE sale_line_cost_basis SET unit_numerator=999','DELETE FROM sale_line_cost_basis'):
                with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE_VALIDATED_DATA'):db.execute(sql)

    def test_customer_lifecycle_fences_new_activity_but_keeps_history(self):
        self.assertIn('activeCustomer(cid);val total=frozen',REPO)
        self.assertIn('val customer=customerId?.let(::activeCustomer)',REPO)
        self.assertIn('auth("accounts.read");customer(customerId)',REPO)
        self.assertIn('dashboardAuthorizer!!.invoke(sid,"supplier.accounts")',REPO)
        self.assertIn('COALESCE(cp.active,1) active',REPO)
