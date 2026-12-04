"""CP-CONST03 isolated account/cash risk bench, NOT Android execution."""
from pathlib import Path
import json
from kernel import require,integer,text,canonical,ident
from cash_kernel import CashKernel
class AccountKernel(CashKernel):
 def __init__(self,*args,**kwargs):
  super().__init__(*args,**kwargs)
  self.db.executescript(Path(__file__).with_name('accounts_schema.sql').read_text())
 def customer(self,cid,store):
  c=self.one('SELECT c.* FROM customers c JOIN customer_stores cs ON cs.customer=c.id WHERE c.id=? AND cs.store=?',(cid,store))
  require(c is not None,'CUSTOMER_UNKNOWN_OR_FORBIDDEN');return c
 def execute(self,a,store,permission,op,payload,work):
  base=work
  def work(at):
   if permission=='sale.validate' and payload.get('customer') is not None:self.customer(payload['customer'],store)
   result=base(at)
   if permission=='sale.validate':
    self.db.execute('DELETE FROM draft_context WHERE id=? AND actor=? AND store=?',(op,a.id,store))
    self.db.execute('DELETE FROM drafts WHERE id=? AND actor=? AND store=?',(op,a.id,store))
   if permission=='customers.write':
    self.db.execute('INSERT INTO customer_stores VALUES(?,?)',(result['customer'],store))
   if permission=='payment.receive':
    p=self.one('SELECT * FROM payments WHERE op=?',(op,))
    s=self.one('SELECT total,customer FROM sales WHERE id=?',(p['sale'],))
    paid=self.one('SELECT SUM(amount) v FROM payments WHERE sale=?',(p['sale'],))['v']
    receipt={'id':'PAY-'+ident(),'payment':p['id'],'sale':p['sale'],'store':store,'amount':p['amount'],'method':p['method'],'at':at,'paid_total':paid,'due':s['total']-paid}
    self.db.execute('INSERT INTO payment_receipts VALUES(?,?,?)',(receipt['id'],p['id'],canonical(receipt)))
    result={**result,'receipt':receipt}
   return result
  return super().execute(a,store,permission,op,payload,work)
 def statement(self,a,store,cid):
  self.authorize(a,store,'accounts.read');self.customer(cid,store)
  with self.tx():
   rows=self.rows('SELECT ae.*,o.at,o.device FROM account_entries ae JOIN sales s ON s.id=ae.sale JOIN operations o ON o.id=ae.op WHERE ae.customer=? AND s.store=? ORDER BY o.at,ae.rowid',(cid,store))
   balance=0;entries=[]
   for row in rows:
    before=balance;balance+=row['amount'];entries.append({**dict(row),'before':before,'after':balance})
   return {'customer':cid,'opening':0,'entries':entries,'closing':balance}
 def invoice_status(self,a,store,sale):
  self.authorize(a,store,'sale.read')
  s=self.one('SELECT * FROM sales WHERE id=? AND store=?',(sale,store));require(s is not None,'SALE_UNKNOWN_OR_FORBIDDEN')
  paid=self.one('SELECT COALESCE(SUM(amount),0) v FROM payments WHERE sale=?',(sale,))['v']
  return {'sale':sale,'total':s['total'],'paid':paid,'due':s['total']-paid}
 def save_cart(self,a,store,did,lines,customer=None):
  self.authorize(a,store,'sale.draft');text(did)
  if customer is not None:self.customer(customer,store)
  require(isinstance(lines,list),'INVALID_LINES')
  with self.tx():
   prior=self.one('SELECT actor,store FROM drafts WHERE id=?',(did,));require(not prior or (prior['actor']==a.id and prior['store']==store),'DRAFT_SCOPE_CONFLICT')
   if self.one('SELECT id FROM operations WHERE id=?',(did,)):return
   self.db.execute('DELETE FROM draft_context WHERE actor=? AND store=?',(a.id,store))
   self.db.execute('DELETE FROM drafts WHERE actor=? AND store=?',(a.id,store))
   if lines:
    self.db.execute('INSERT INTO drafts VALUES(?,?,?,?,?)',(did,store,a.id,canonical(lines),'2026-11-20T00:00:00Z'))
    self.db.execute('INSERT INTO draft_context VALUES(?,?,?,?)',(did,store,a.id,customer))
 def resume_cart(self,a,store,did):
  lines=self.resume(a,store,did)
  c=self.one('SELECT customer FROM draft_context WHERE id=? AND actor=? AND store=?',(did,a.id,store))
  return {'lines':lines,'customer':c['customer'] if c else None}
