"""Exercise the exact SQL asset loaded by the native repository, using synthetic test fixtures."""
import unittest,sqlite3,json
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
Q=json.loads((ROOT/'android-client/app/src/main/assets/read_queries.json').read_text())
class ReadQueryTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.row_factory=sqlite3.Row
  self.db.executescript((ROOT/'risk-prototype/schema.sql').read_text())
  self.db.execute("INSERT INTO products VALUES('p','Produit','u',100)")
  self.db.execute("INSERT INTO lots VALUES('l','S')")
  self.db.execute("INSERT INTO supplies VALUES('s','l','p','F','FAC','1','boite',1000000,NULL)")
  self.op('r','2026-11-18T10:00:00Z');self.move('m1','r',10000)
  self.op('a','2026-11-19T10:00:00Z');self.move('m2','a',-2000)
  self.op('p','2026-11-20T10:00:00Z');self.move('m3','p',3000,'TO_DECIDE')
 def tearDown(self):self.db.close()
 def op(self,id,at,store='S'):self.db.execute('INSERT INTO operations VALUES(?,?,?,?,?,?,?)',(id,store,'actor','device','fingerprint','{}',at))
 def move(self,id,op,qty,bucket='AVAILABLE'):self.db.execute('INSERT INTO movements VALUES(?,?,?,?,?,?,?)',(id,op,'S','s',bucket,qty,'Test'))
 def sale(self,id,at,total=1000,store='S'):
  self.op(id,at,store);self.db.execute('INSERT INTO sales VALUES(?,?,?,?,?)',(id,id,store,None,total))
 def payment(self,id,sale,at,amount,method='CASH'):
  self.op(id,at);self.db.execute('INSERT INTO payments VALUES(?,?,?,?,?)',(id,id,sale,method,amount))
 def report(self,key,start='',end='',store='S'):return [dict(x) for x in self.db.execute(Q[key],(store,start,start,end,end))]
 def history(self,before=9223372036854775807,limit=30,store='S'):return [dict(x) for x in self.db.execute(Q['history'],(store,'s',before,limit))]
 def test_history_newest_first(self):self.assertEqual(['m3','m2','m1'],[x['id'] for x in self.history()])
 def test_history_bucket_balances(self):self.assertEqual([3000,8000,10000],[x['balance'] for x in self.history()])
 def test_history_keyset_no_duplicate(self):
  first=self.history(limit=2);last=self.history(first[-1]['cursor']);self.assertEqual(['m1'],[x['id'] for x in last])
 def test_history_scope(self):self.assertEqual([],self.history(store='OTHER'))
 def test_history_reason_actor(self):
  x=self.history()[0];self.assertEqual('Test',x['reason']);self.assertEqual('actor',x['actor']);self.assertEqual('device',x['device'])
 def test_empty_report(self):self.assertEqual({'count':0,'total':0},self.report('sales')[0])
 def test_sales_over_hundred(self):
  for i in range(125):self.sale('sale'+str(i),'2026-11-20T10:00:00Z')
  self.assertEqual({'count':125,'total':125000},self.report('sales')[0])
 def test_sales_inclusive_dates(self):
  self.sale('s1','2026-11-18T23:59:59Z');self.sale('s2','2026-11-19T00:00:00Z');self.sale('s3','2026-11-20T23:59:59Z')
  self.assertEqual(2,self.report('sales','2026-11-19','2026-11-20')[0]['count'])
 def test_sales_scope(self):
  self.sale('s1','2026-11-20T10:00:00Z',store='OTHER');self.assertEqual(0,self.report('sales')[0]['count'])
 def test_payment_uses_payment_date(self):
  self.sale('s1','2026-11-18T10:00:00Z');self.payment('pay','s1','2026-11-20T10:00:00Z',400)
  self.assertEqual(0,self.report('sales','2026-11-20','2026-11-20')[0]['count'])
  self.assertEqual(400,self.report('payments','2026-11-20','2026-11-20')[0]['amount'])
 def test_payments_grouped(self):
  self.sale('s1','2026-11-18T10:00:00Z');self.payment('p1','s1','2026-11-20T10:00:00Z',200);self.payment('p2','s1','2026-11-20T10:00:00Z',300,'MOBILE_MONEY')
  self.assertEqual({'CASH':200,'MOBILE_MONEY':300},{x['method']:x['amount'] for x in self.report('payments')})
 def test_due_is_current(self):
  self.sale('s1','2026-11-18T10:00:00Z');self.payment('pay','s1','2026-11-20T10:00:00Z',400)
  self.assertEqual({'count':1,'amount':600},dict(self.db.execute(Q['due'],('S',)).fetchone()))
 def test_fully_paid_excluded(self):
  self.sale('s1','2026-11-18T10:00:00Z');self.payment('pay','s1','2026-11-20T10:00:00Z',1000)
  self.assertEqual({'count':0,'amount':0},dict(self.db.execute(Q['due'],('S',)).fetchone()))
 def test_history_stable_after_new_move(self):
  first=self.history(limit=2);self.op('new','2026-11-21T00:00:00Z');self.move('m4','new',-1000)
  self.assertEqual(['m1'],[x['id'] for x in self.history(first[-1]['cursor'])])
if __name__=='__main__':unittest.main()
