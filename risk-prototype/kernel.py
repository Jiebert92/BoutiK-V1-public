"""Isolated SQLite risk prototype, NOT the Android persistence adapter.
No seed data, no network, no cryptography, no production authentication.
Quantities: integer thousandths of base unit; money: integer XAF.
Rounding is a test policy (half-up per supply line), not a newly locked product rule.
"""
from dataclasses import dataclass
from contextlib import contextmanager
from datetime import datetime, timezone, date
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path
import hashlib, json, sqlite3, uuid

MAX = 10**12
class RuleError(ValueError): pass

def require(ok, code):
    if not ok: raise RuleError(code)
def integer(v, low=0):
    require(type(v) is int and low <= v <= MAX, 'INVALID_INTEGER')
    return v
def text(v):
    require(isinstance(v,str) and 0<len(v.strip())<=500, 'INVALID_TEXT')
    return v.strip()
def canonical(v): return json.dumps(v, sort_keys=True, ensure_ascii=False, separators=(',',':'))
def ident(): return str(uuid.uuid4())
def amount(qty, price):
    integer(qty,1); integer(price)
    value=int((Decimal(qty)*Decimal(price)/1000).quantize(Decimal('1'),rounding=ROUND_HALF_UP))
    return integer(value)

@dataclass(frozen=True)
class Actor:
    id: str
    role: str
    device: str
    stores: frozenset
    permissions: frozenset

class Kernel:
    def __init__(self,path=':memory:',today=None):
        self.db=sqlite3.connect(path,timeout=10,isolation_level=None)
        self.db.row_factory=sqlite3.Row
        self.db.execute('PRAGMA foreign_keys=ON')
        self.db.execute('PRAGMA journal_mode=WAL')
        self.db.execute('PRAGMA synchronous=FULL')
        self.db.executescript(Path(__file__).with_name('schema.sql').read_text())
        self.today=today or date.today
    def close(self): self.db.close()
    def one(self,sql,args=()): return self.db.execute(sql,args).fetchone()
    def rows(self,sql,args=()): return self.db.execute(sql,args).fetchall()
    def authorize(self,a,store,permission):
        text(a.id);text(a.role);text(a.device);text(store)
        require(store in a.stores,'STORE_FORBIDDEN')
        require(permission in a.permissions,'PERMISSION_DENIED')
    @contextmanager
    def tx(self):
        self.db.execute('BEGIN IMMEDIATE')
        try:
            yield
            self.db.execute('COMMIT')
        except BaseException:
            self.db.execute('ROLLBACK')
            raise
    def execute(self,a,store,permission,op,payload,work):
        self.authorize(a,store,permission);text(op)
        fp=hashlib.sha256(canonical({'permission':permission,'payload':payload}).encode()).hexdigest()
        with self.tx():
            prior=self.one('SELECT * FROM operations WHERE id=?',(op,))
            if prior:
                require(prior['store']==store and prior['actor']==a.id,'OPERATION_SCOPE_CONFLICT')
                require(prior['fingerprint']==fp,'IDEMPOTENCY_CONFLICT')
                return json.loads(prior['result'])
            at=datetime.now(timezone.utc).isoformat()
            result=work(at)
            self.db.execute('INSERT INTO operations VALUES(?,?,?,?,?,?,?)',(op,store,a.id,a.device,fp,canonical(result),at))
            return result
    def log(self,a,store,op,at,obj,event,reason,before,after):
        self.db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',(ident(),op,a.id,a.role,a.device,store,at,obj,event,text(reason),canonical(before),canonical(after)))
    def add_product(self,a,store,op,pid,name,unit,price):
        payload=[text(pid),text(name),text(unit),integer(price)]
        def work(at):
            self.db.execute('INSERT INTO products VALUES(?,?,?,?)',payload)
            self.log(a,store,op,at,pid,'PRODUCT_CREATED','Création référentiel',{},dict(zip(['id','name','unit','price'],payload)))
            return {'product':pid}
        return self.execute(a,store,'catalog.write',op,payload,work)
    def add_customer(self,a,store,op,cid,name,limit):
        payload=[text(cid),text(name),integer(limit)]
        def work(at):
            self.db.execute('INSERT INTO customers VALUES(?,?,?)',payload)
            self.log(a,store,op,at,cid,'CUSTOMER_CREATED','Création client',{}, {'credit_limit':limit})
            return {'customer':cid}
        return self.execute(a,store,'customers.write',op,payload,work)
    def supply(self,a,store,op,sid,lot,product,supplier,invoice,native_qty,native_pack,ordered,expiry=None):
        for v in [sid,lot,product,supplier,invoice,native_qty,native_pack]: text(v)
        integer(ordered,1)
        if expiry is not None: date.fromisoformat(expiry)
        payload=[sid,lot,product,supplier,invoice,native_qty,native_pack,ordered,expiry]
        def work(at):
            existing=self.one('SELECT store FROM lots WHERE id=?',(lot,))
            require(not existing or existing['store']==store,'LOT_STORE_CONFLICT')
            if not existing: self.db.execute('INSERT INTO lots VALUES(?,?)',(lot,store))
            self.db.execute('INSERT INTO supplies VALUES(?,?,?,?,?,?,?,?,?)',payload)
            self.log(a,store,op,at,sid,'SUPPLY_ORDERED','Approvisionnement commandé',{}, {'ordered':ordered,'native_qty':native_qty,'native_pack':native_pack})
            return {'supply':sid,'available':0}
        return self.execute(a,store,'buy.write',op,payload,work)
    def stock(self,supply,bucket='AVAILABLE'):
        return self.one('SELECT COALESCE(SUM(qty),0) q FROM movements WHERE supply=? AND bucket=?',(supply,bucket))['q']
    def get_supply(self,sid,store):
        s=self.one('SELECT s.*,l.store,p.name,p.unit FROM supplies s JOIN lots l ON l.id=s.lot JOIN products p ON p.id=s.product WHERE s.id=?',(sid,))
        require(s is not None,'SUPPLY_UNKNOWN');require(s['store']==store,'STORE_FORBIDDEN')
        return s
    def move(self,op,store,sid,bucket,qty,reason):
        self.db.execute('INSERT INTO movements VALUES(?,?,?,?,?,?,?)',(ident(),op,store,sid,bucket,qty,reason))
    def receive(self,a,store,op,sid,received,accepted,refused,pending,reason):
        for v in [received,accepted,refused,pending]: integer(v)
        require(received>0 and received==accepted+refused+pending,'RECEIPT_PARTITION_INVALID');text(reason)
        payload=[sid,received,accepted,refused,pending,reason]
        def work(at):
            s=self.get_supply(sid,store)
            prev=self.one('SELECT COALESCE(SUM(received),0) q FROM receipts WHERE supply=?',(sid,))['q']
            require(prev+received<=s['ordered'],'OVER_RECEIPT')
            # Refused quantities are not sellable; pending quantities enter TO_DECIDE.
            self.db.execute('INSERT INTO receipts VALUES(?,?,?,?,?,?,?)',(ident(),op,sid,received,accepted,refused,pending))
            if accepted: self.move(op,store,sid,'AVAILABLE',accepted,reason)
            if pending: self.move(op,store,sid,'TO_DECIDE',pending,reason)
            self.log(a,store,op,at,sid,'RECEIPT_VALIDATED',reason,{'received':prev},{'received':prev+received,'accepted':accepted,'refused':refused,'pending':pending})
            return {'supply':sid,'available':self.stock(sid),'received_total':prev+received}
        return self.execute(a,store,'receive.validate',op,payload,work)
    def resolve_pending(self,a,store,op,sid,accepted,refused,reason,fail_after_debit=False):
        integer(accepted);integer(refused);quantity=integer(accepted+refused,1);text(reason)
        payload=['RESOLVE_PENDING',sid,accepted,refused,reason]
        def work(at):
            supply=self.get_supply(sid,store)
            before=self.stock(sid,'TO_DECIDE')
            require(quantity<=before,'PENDING_QUANTITY_EXCEEDED')
            if accepted:
                require(not supply['expiry'] or date.fromisoformat(supply['expiry'])>=self.today(),'EXPIRED_NOT_SELLABLE')
            self.move(op,store,sid,'TO_DECIDE',-quantity,reason)
            require(not fail_after_debit,'TEST_FAILURE_AFTER_PENDING_DEBIT')
            if accepted:self.move(op,store,sid,'AVAILABLE',accepted,reason)
            result={'supply':sid,'accepted':accepted,'refused':refused,'pending':before-quantity}
            self.log(a,store,op,at,sid,'PENDING_RESOLVED',reason,{'pending':before},result)
            return result
        return self.execute(a,store,'receive.validate',op,payload,work)

    def count_stock(self,a,store,op,sid,expected,counted,reason,fail_after_move=False):
        integer(expected);integer(counted);text(reason)
        payload=['STOCK_COUNT',sid,expected,counted,reason]
        def work(at):
            supply=self.get_supply(sid,store);current=self.stock(sid)
            require(current==expected,'STOCK_CHANGED_RECOUNT_REQUIRED')
            delta=counted-current
            if delta>0:require(not supply['expiry'] or date.fromisoformat(supply['expiry'])>=self.today(),'EXPIRED_NOT_SELLABLE')
            if delta:self.move(op,store,sid,'AVAILABLE',delta,reason)
            require(not fail_after_move,'TEST_FAILURE_AFTER_COUNT')
            result={'supply':sid,'before':current,'counted':counted,'difference':delta}
            self.log(a,store,op,at,sid,'STOCK_COUNT_VALIDATED',reason,{'available':current},result)
            return result
        return self.execute(a,store,'stock.count',op,payload,work)

    def quarantine_stock(self,a,store,op,sid,quantity,release,reason,fail_after_debit=False):
        integer(quantity,1);require(type(release) is bool,'INVALID_RELEASE');text(reason)
        def work(at):
            item=self.get_supply(sid,store)
            source='QUARANTINE' if release else 'AVAILABLE'
            target='AVAILABLE' if release else 'QUARANTINE'
            before=self.stock(sid,source);require(quantity<=before,'INSUFFICIENT_SOURCE_STOCK')
            if release:require(not item['expiry'] or date.fromisoformat(item['expiry'])>=self.today(),'EXPIRED_NOT_SELLABLE')
            integer(self.stock(sid,target)+quantity)
            self.move(op,store,sid,source,-quantity,reason)
            require(not fail_after_debit,'TEST_FAILURE_QUARANTINE')
            self.move(op,store,sid,target,quantity,reason)
            result={'supply':sid,'available':self.stock(sid),'quarantine':self.stock(sid,'QUARANTINE')}
            self.log(a,store,op,at,sid,'QUARANTINE_RELEASED' if release else 'STOCK_QUARANTINED',reason,{'source':source,'quantity':before},result)
            return result
        return self.execute(a,store,'stock.release' if release else 'stock.hold',op,['QUARANTINE',sid,quantity,release,reason],work)

    def customer_balance(self,cid):
        return self.one('SELECT COALESCE(SUM(amount),0) b FROM account_entries WHERE customer=?',(cid,))['b']
    def sale(self,a,store,op,lines,payments,customer=None,reason='Vente',fail_at=None):
        require(isinstance(lines,list) and 0<len(lines)<=200,'CART_EMPTY_OR_TOO_LARGE')
        require(isinstance(payments,list) and len(payments)<=20,'INVALID_PAYMENTS');text(reason)
        # Failpoint excluded from business fingerprint; used only by risk tests.
        payload={'lines':lines,'payments':payments,'customer':customer,'reason':reason}
        def work(at):
            grouped={}
            for line in lines:
                sid=text(line['supply']);q=integer(line['qty'],1);price=integer(line['price'])
                key=(sid,price);grouped[key]=integer(grouped.get(key,0)+q,1)
            need={};priced=[];total=0
            for (sid,price),q in sorted(grouped.items()):
                s=self.get_supply(sid,store)
                require(not s['expiry'] or date.fromisoformat(s['expiry'])>=self.today(),'EXPIRED_NOT_SELLABLE')
                need[sid]=integer(need.get(sid,0)+q,1)
                value=amount(q,price);total=integer(total+value)
                priced.append({'supply':sid,'product':s['product'],'name':s['name'],'unit':s['unit'],'qty':q,'price':price,'amount':value})
            require(total>0,'ZERO_TOTAL_NOT_SUPPORTED')
            for sid,q in need.items(): require(self.stock(sid)>=q,'INSUFFICIENT_AVAILABLE_STOCK')
            paid=0
            for pay in payments:
                require(pay['method'] in ['CASH','MOBILE_MONEY','CARD'],'PAYMENT_METHOD_INVALID')
                paid=integer(paid+integer(pay['amount'],1))
            require(paid<=total,'OVERPAYMENT')
            due=total-paid
            if customer is not None: require(self.one('SELECT id FROM customers WHERE id=?',(customer,)) is not None,'CUSTOMER_UNKNOWN')
            if due:
                require(customer is not None,'CREDIT_REQUIRES_IDENTIFIED_CUSTOMER')
                self.authorize(a,store,'credit.allow')
                c=self.one('SELECT credit_limit FROM customers WHERE id=?',(customer,))
                require(self.customer_balance(customer)+due<=c['credit_limit'],'CREDIT_LIMIT_EXCEEDED')
            saleid='SALE-'+ident();invoice='INV-'+ident()
            self.db.execute('INSERT INTO sales VALUES(?,?,?,?,?)',(saleid,op,store,customer,total))
            for line in priced:
                self.db.execute('INSERT INTO sale_lines VALUES(?,?,?,?,?,?)',(ident(),saleid,line['supply'],line['qty'],line['price'],line['amount']))
            for sid,q in need.items(): self.move(op,store,sid,'AVAILABLE',-q,reason)
            if fail_at=='after_stock': raise RuntimeError('TEST_CRASH_AFTER_STOCK')
            snapshot={'id':invoice,'sale':saleid,'store':store,'customer':customer,'customer_label':self.one('SELECT name FROM customers WHERE id=?',(customer,))['name'] if customer else 'Client anonyme','lines':priced,'total':total,'paid':paid,'due':due,'at':at,'currency':'XAF','internal_non_fiscal':True}
            self.db.execute('INSERT INTO invoices VALUES(?,?,?)',(invoice,saleid,canonical(snapshot)))
            for pay in payments: self.db.execute('INSERT INTO payments VALUES(?,?,?,?,?)',(ident(),op,saleid,pay['method'],pay['amount']))
            if customer:
                self.db.execute('INSERT INTO account_entries VALUES(?,?,?,?,?)',(ident(),op,customer,saleid,total))
                if paid: self.db.execute('INSERT INTO account_entries VALUES(?,?,?,?,?)',(ident(),op,customer,saleid,-paid))
            self.log(a,store,op,at,saleid,'SALE_VALIDATED',reason,{}, {'invoice':invoice,'total':total,'paid':paid,'due':due})
            return {'sale':saleid,'invoice':invoice,'total':total,'paid':paid,'due':due}
        return self.execute(a,store,'sale.validate',op,payload,work)
    def settle(self,a,store,op,sale,method,value,reason):
        integer(value,1);require(method in ['CASH','MOBILE_MONEY','CARD'],'PAYMENT_METHOD_INVALID');text(reason)
        payload=[sale,method,value,reason]
        def work(at):
            s=self.one('SELECT * FROM sales WHERE id=?',(sale,));require(s is not None,'SALE_UNKNOWN');require(s['store']==store,'STORE_FORBIDDEN')
            paid=self.one('SELECT COALESCE(SUM(amount),0) p FROM payments WHERE sale=?',(sale,))['p']
            require(value<=s['total']-paid,'OVERPAYMENT')
            self.db.execute('INSERT INTO payments VALUES(?,?,?,?,?)',(ident(),op,sale,method,value))
            if s['customer']: self.db.execute('INSERT INTO account_entries VALUES(?,?,?,?,?)',(ident(),op,s['customer'],sale,-value))
            self.log(a,store,op,at,sale,'PAYMENT_RECEIVED',reason,{'paid':paid},{'paid':paid+value})
            return {'sale':sale,'paid':paid+value,'due':s['total']-paid-value}
        return self.execute(a,store,'payment.receive',op,payload,work)
    def hold(self,a,store,op,sid,qty,reason):
        integer(qty,1);text(reason)
        def work(at):
            self.get_supply(sid,store);before=self.stock(sid);require(before>=qty,'INSUFFICIENT_AVAILABLE_STOCK')
            self.move(op,store,sid,'AVAILABLE',-qty,reason);self.move(op,store,sid,'TO_DECIDE',qty,reason)
            self.log(a,store,op,at,sid,'STOCK_TO_DECIDE',reason,{'available':before},{'available':before-qty,'to_decide':self.stock(sid,'TO_DECIDE')})
            return {'available':before-qty,'to_decide':self.stock(sid,'TO_DECIDE'),'confirmed_loss':False}
        return self.execute(a,store,'stock.hold',op,[sid,qty,reason],work)
    def draft(self,a,store,did,payload):
        self.authorize(a,store,'sale.draft');text(did)
        with self.tx():
            prior=self.one('SELECT actor,store FROM drafts WHERE id=?',(did,))
            require(not prior or (prior['actor']==a.id and prior['store']==store),'DRAFT_SCOPE_CONFLICT')
            self.db.execute('INSERT INTO drafts VALUES(?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload,at=excluded.at',(did,store,a.id,canonical(payload),datetime.now(timezone.utc).isoformat()))
    def resume(self,a,store,did):
        self.authorize(a,store,'sale.draft')
        d=self.one('SELECT * FROM drafts WHERE id=?',(did,));require(d is not None,'DRAFT_UNKNOWN');require(d['actor']==a.id and d['store']==store,'DRAFT_SCOPE_CONFLICT')
        return json.loads(d['payload'])
