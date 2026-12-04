"""Exact native browse SQL, exercised on synthetic SQLite fixtures."""
import unittest,sqlite3,json
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
Q=json.loads((ROOT/'android-client/app/src/main/assets/browse_queries.json').read_text())
class BrowseTests(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:');self.db.row_factory=sqlite3.Row;self.db.executescript((ROOT/'risk-prototype/schema.sql').read_text());self.db.executescript("CREATE VIEW sale_financial AS SELECT s.*,0 credits,COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.sale=s.id),0) cash_paid,0 advance_paid,0 refunded FROM sales s;CREATE VIEW sale_balances AS SELECT f.*,cash_paid+advance_paid paid,total-credits net_total,MAX(total-credits-cash_paid-advance_paid,0) due,MAX(cash_paid+advance_paid-total+credits-refunded,0) refundable FROM sale_financial f;")
  for i in range(125):self.sale(i)
 def tearDown(self):self.db.close()
 def sale(self,i,store='S',at='2026-11-20T10:00:00Z'):
  sid='s'+str(i);op='o'+str(i);invoice='INV-'+str(i)
  self.db.execute('INSERT INTO operations VALUES(?,?,?,?,?,?,?)',(op,store,'actor','device','fp','{}',at))
  self.db.execute('INSERT INTO sales VALUES(?,?,?,?,?)',(sid,op,store,None,1000))
  self.db.execute('INSERT INTO invoices VALUES(?,?,?)',(invoice,sid,json.dumps(dict(invoice=invoice,sale=sid,total=1000,at=at))))
  self.db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',('a'+str(i),op,'actor','OWNER','device',store,at,sid,'SALE_VALIDATED','Controle '+str(i),'{}','{}'))
 def invoices(self,q='',start='',end='',status='ALL',before=9223372036854775807,limit=30,store='S'):
  return [dict(x) for x in self.db.execute(Q['invoices'],(store,before,q,q,q,start,start,end,end,status,status,status,limit))]
 def audit(self,q='',start='',end='',before=9223372036854775807,limit=30,store='S'):
  return [dict(x) for x in self.db.execute(Q['audit'],(store,before,q,q,q,q,q,q,start,start,end,end,limit))]
 def pay(self,sale='s0',amount=1000):
  self.db.execute("INSERT INTO operations VALUES('pay','S','actor','device','fp','{}','2026-11-21T00:00:00Z')")
  self.db.execute("INSERT INTO payments VALUES('pay','pay',?,'CASH',?)",(sale,amount))
 def test_invoice_paging_reaches_all(self):
  ids=[];cursor=9223372036854775807
  while True:
   rows=self.invoices(before=cursor)
   if not rows:break
   ids.extend(x['invoice'] for x in rows);cursor=rows[-1]['cursor']
  self.assertEqual(125,len(ids));self.assertEqual(125,len(set(ids)))
 def test_audit_paging_reaches_all(self):
  ids=[];cursor=9223372036854775807
  while True:
   rows=self.audit(before=cursor)
   if not rows:break
   ids.extend(x['id'] for x in rows);cursor=rows[-1]['cursor']
  self.assertEqual(125,len(set(ids)))
 def test_invoice_reference(self):self.assertEqual('INV-124',self.invoices(q='inv-124')[0]['invoice'])
 def test_sale_reference(self):self.assertEqual('s124',self.invoices(q='s124')[0]['sale'])
 def test_scope_invoices(self):self.assertEqual([],self.invoices(store='OTHER'))
 def test_scope_audit(self):self.assertEqual([],self.audit(store='OTHER'))
 def test_paid(self):self.pay();self.assertEqual(['INV-0'],[x['invoice'] for x in self.invoices(status='PAID')])
 def test_due_excludes_paid(self):self.pay();self.assertNotIn('INV-0',[x['invoice'] for x in self.invoices(status='DUE',limit=200)])
 def test_partial_due(self):self.pay(amount=400);row=self.invoices(q='INV-0',status='DUE')[0];self.assertEqual(400,row['paid']);self.assertEqual(1000,row['total'])
 def test_payment_does_not_change_payload(self):
  before=self.invoices(q='INV-0')[0]['payload'];self.pay();self.assertEqual(before,self.invoices(q='INV-0')[0]['payload'])
 def test_invoice_dates(self):self.assertEqual([],self.invoices(start='2026-11-21'));self.assertEqual(30,len(self.invoices(start='2026-11-20',end='2026-11-20')))
 def test_audit_dates(self):self.assertEqual([],self.audit(end='2026-11-19'));self.assertEqual(30,len(self.audit(start='2026-11-20',end='2026-11-20')))
 def test_audit_reason(self):self.assertEqual('a124',self.audit(q='Controle 124')[0]['id'])
 def test_audit_event(self):self.assertEqual(30,len(self.audit(q='sale_validated')))
 def test_audit_actor(self):self.assertEqual(30,len(self.audit(q='actor')))
 def test_audit_operation(self):self.assertEqual('a124',self.audit(q='o124')[0]['id'])
 def test_literal_percent(self):self.assertEqual([],self.invoices(q='%'));self.assertEqual([],self.audit(q='%'))
 def test_injection_is_literal(self):self.assertEqual([],self.invoices(q="' OR 1=1 --"));self.assertEqual([],self.audit(q="' OR 1=1 --"))
 def test_cursor_stable_on_insert(self):
  page=self.invoices(limit=30);self.sale(125);older=self.invoices(before=page[-1]['cursor'],limit=200)
  self.assertEqual(95,len(older));self.assertNotIn('INV-125',[x['invoice'] for x in older])
 def test_reads_no_writes(self):
  before=list(self.db.iterdump());self.invoices();self.audit();self.assertEqual(before,list(self.db.iterdump()))
if __name__=='__main__':unittest.main()
