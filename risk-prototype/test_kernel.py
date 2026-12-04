import unittest, tempfile, json, sqlite3, threading
from pathlib import Path
from datetime import date
from dataclasses import replace
from kernel import Kernel, Actor, RuleError, amount

PERMS=frozenset(['catalog.write','customers.write','buy.write','receive.validate','sale.validate','credit.allow','payment.receive','stock.hold','sale.draft'])
OWNER=Actor('owner','OWNER','device-A',frozenset(['BPR','AKW']),PERMS)
class KernelTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.path=str(Path(self.tmp.name)/'test.sqlite');self.k=Kernel(self.path,today=lambda:date(2026,11,20))
        self.k.add_product(OWNER,'BPR','prod','p1','Câble','m',850)
        self.k.add_customer(OWNER,'BPR','cust','c1','Client test',10000)
        self.k.supply(OWNER,'BPR','supply','s1','lot1','p1','supplier1','F-001','1','rouleau',100000)
    def tearDown(self): self.k.close();self.tmp.cleanup()
    def receive(self): return self.k.receive(OWNER,'BPR','receive','s1',100000,100000,0,0,'Contrôle réception')
    def sell(self,op='sale',qty=1000,price=850,pay=None,customer=None,**kw):
        return self.k.sale(OWNER,'BPR',op,[{'supply':'s1','qty':qty,'price':price}],pay if pay is not None else [{'method':'CASH','amount':amount(qty,price)}],customer,**kw)
    def n(self,t): return self.k.one('SELECT COUNT(*) n FROM '+t)['n']
    def test_order_does_not_increase_stock(self): self.assertEqual(self.k.stock('s1'),0)
    def test_receipt_partition(self):
        self.k.receive(OWNER,'BPR','r','s1',10000,7000,1000,2000,'Partiel')
        self.assertEqual(self.k.stock('s1'),7000);self.assertEqual(self.k.stock('s1','TO_DECIDE'),2000)
    def test_receipt_partition_invalid(self):
        with self.assertRaisesRegex(RuleError,'PARTITION'):self.k.receive(OWNER,'BPR','r','s1',10000,7000,0,0,'Erreur')
        self.assertEqual(self.n('receipts'),0)
    def test_over_receipt(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'OVER_RECEIPT'):self.k.receive(OWNER,'BPR','r2','s1',1000,1000,0,0,'Trop')
    def test_receipt_idempotent(self):
        self.assertEqual(self.receive(),self.receive());self.assertEqual(self.k.stock('s1'),100000);self.assertEqual(self.n('receipts'),1)
    def test_partial_receipts(self):
        self.k.receive(OWNER,'BPR','r1','s1',40000,40000,0,0,'Partiel');self.k.receive(OWNER,'BPR','r2','s1',60000,60000,0,0,'Solde');self.assertEqual(self.k.stock('s1'),100000)
    def test_native_preserved(self):
        self.receive();self.sell(qty=7500)
        s=self.k.one('SELECT * FROM supplies WHERE id=?',('s1',));self.assertEqual((s['native_qty'],s['native_pack']),('1','rouleau'));self.assertEqual(self.k.stock('s1'),92500)
    def test_multi_supplier_same_lot(self):
        self.k.supply(OWNER,'BPR','supply2','s2','lot1','p1','supplier2','F-002','2','couronnes',200000);self.assertEqual(self.n('lots'),1);self.assertEqual(self.n('supplies'),2)
    def test_anonymous_invoice(self):
        self.receive();s=self.sell();self.assertEqual(self.n('invoices'),1);v=json.loads(self.k.one('SELECT snapshot FROM invoices')['snapshot']);self.assertEqual(v['customer_label'],'Client anonyme');self.assertTrue(v['internal_non_fiscal']);self.assertEqual(self.k.stock('s1'),99000)
    def test_sale_idempotent(self):
        self.receive();self.assertEqual(self.sell(),self.sell());self.assertEqual(self.n('sales'),1);self.assertEqual(self.n('payments'),1);self.assertEqual(self.k.stock('s1'),99000)
    def test_idempotency_payload_conflict(self):
        self.receive();self.sell()
        with self.assertRaisesRegex(RuleError,'IDEMPOTENCY_CONFLICT'):self.sell(qty=2000)
    def test_atomic_rollback(self):
        self.receive();before=self.n('operations')
        with self.assertRaisesRegex(RuntimeError,'TEST_CRASH'):self.sell(fail_at='after_stock')
        for t in ['sales','invoices','payments','sale_lines']:self.assertEqual(self.n(t),0)
        self.assertEqual(self.k.stock('s1'),100000);self.assertEqual(self.n('operations'),before)
        self.sell();self.assertEqual(self.n('invoices'),1)
    def test_oversell(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'INSUFFICIENT'):self.sell(qty=101000)
        self.assertEqual(self.n('sales'),0)
    def test_duplicate_lines_stock_checked_together(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'INSUFFICIENT'):self.k.sale(OWNER,'BPR','s',[{'supply':'s1','qty':60000,'price':850},{'supply':'s1','qty':60000,'price':800}],[{'method':'CASH','amount':99000}])
    def test_held_stock_not_sellable(self):
        self.receive();self.k.hold(OWNER,'BPR','h','s1',99000,'Contrôle physique')
        with self.assertRaisesRegex(RuleError,'INSUFFICIENT'):self.sell(qty=2000)
        self.assertEqual(self.k.stock('s1','TO_DECIDE'),99000)
    def test_hold_is_not_loss(self):
        self.receive();h=self.k.hold(OWNER,'BPR','h','s1',1000,'Doute');self.assertFalse(h['confirmed_loss']);self.assertEqual(self.k.stock('s1')+self.k.stock('s1','TO_DECIDE'),100000)
    def test_expired_not_sellable(self):
        self.k.supply(OWNER,'BPR','s2','expired','lot2','p1','sup','F','1','rouleau',1000,'2026-11-19');self.k.receive(OWNER,'BPR','r2','expired',1000,1000,0,0,'Reçu')
        with self.assertRaisesRegex(RuleError,'EXPIRED'):self.k.sale(OWNER,'BPR','s',[{'supply':'expired','qty':1000,'price':850}],[{'method':'CASH','amount':850}])
    def test_price_negotiated_not_catalog(self):
        self.receive();self.sell(price=800);self.assertEqual(self.k.one('SELECT price FROM products')['price'],850)
    def test_mixed_payments(self):
        self.receive();s=self.sell(pay=[{'method':'CASH','amount':350},{'method':'MOBILE_MONEY','amount':500}]);self.assertEqual(s['due'],0);self.assertEqual(self.n('payments'),2)
    def test_anonymous_credit_denied(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'IDENTIFIED'):self.sell(pay=[])
    def test_credit_permission(self):
        self.receive();a=replace(OWNER,permissions=PERMS-{'credit.allow'})
        with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.sale(a,'BPR','s',[{'supply':'s1','qty':1000,'price':850}],[],customer='c1')
    def test_credit_limit(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'CREDIT_LIMIT'):self.sell(qty=20000,pay=[],customer='c1')
    def test_customer_balance_derived(self):
        self.receive();s=self.sell(qty=2000,pay=[{'method':'CASH','amount':700}],customer='c1');self.assertEqual(self.k.customer_balance('c1'),1000);self.k.settle(OWNER,'BPR','pay',s['sale'],'MOBILE_MONEY',1000,'Solde');self.assertEqual(self.k.customer_balance('c1'),0)
    def test_payment_idempotent(self):
        self.receive();s=self.sell(pay=[],customer='c1');p=self.k.settle(OWNER,'BPR','pay',s['sale'],'CASH',850,'Solde');self.assertEqual(p,self.k.settle(OWNER,'BPR','pay',s['sale'],'CASH',850,'Solde'));self.assertEqual(self.n('payments'),1)
    def test_overpayment(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'OVERPAYMENT'):self.sell(pay=[{'method':'CASH','amount':1000}])
    def test_settlement_overpayment(self):
        self.receive();s=self.sell(pay=[],customer='c1')
        with self.assertRaisesRegex(RuleError,'OVERPAYMENT'):self.k.settle(OWNER,'BPR','p',s['sale'],'CASH',900,'Trop')
    def test_invoice_immutable(self):
        self.receive();self.sell()
        with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE'):self.k.db.execute("UPDATE invoices SET snapshot='{}'")
    def test_audit_cannot_delete(self):
        with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE'):self.k.db.execute('DELETE FROM audit')
    def test_movement_immutable(self):
        self.receive()
        with self.assertRaisesRegex(sqlite3.IntegrityError,'IMMUTABLE'):self.k.db.execute('UPDATE movements SET qty=999')
    def test_draft_no_business_impact(self):
        self.k.draft(OWNER,'BPR','d',{'lines':[{'supply':'s1','qty':1000}]});self.assertEqual(self.n('sales'),0);self.assertEqual(self.k.stock('s1'),0);self.assertEqual(self.k.resume(OWNER,'BPR','d')['lines'][0]['qty'],1000)
    def test_draft_other_actor_denied(self):
        self.k.draft(OWNER,'BPR','d',{'lines':[]});a=replace(OWNER,id='other')
        with self.assertRaisesRegex(RuleError,'DRAFT_SCOPE'):self.k.resume(a,'BPR','d')
    def test_store_scope(self):
        self.receive();a=replace(OWNER,stores=frozenset(['AKW']))
        with self.assertRaisesRegex(RuleError,'STORE_FORBIDDEN'):self.k.sale(a,'BPR','s',[{'supply':'s1','qty':1000,'price':850}],[{'method':'CASH','amount':850}])
    def test_supply_cross_store_denied(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'STORE_FORBIDDEN'):self.k.sale(OWNER,'AKW','s',[{'supply':'s1','qty':1000,'price':850}],[{'method':'CASH','amount':850}])
    def test_permission_denied(self):
        self.receive();a=replace(OWNER,permissions=frozenset())
        with self.assertRaisesRegex(RuleError,'PERMISSION'):self.k.sale(a,'BPR','s',[{'supply':'s1','qty':1000,'price':850}],[{'method':'CASH','amount':850}])
    def test_negative_quantity(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'INVALID_INTEGER'):self.sell(qty=-1000)
    def test_boolean_quantity_denied(self):
        self.receive()
        with self.assertRaisesRegex(RuleError,'INVALID_INTEGER'):self.sell(qty=True)
    def test_empty_cart(self):
        with self.assertRaisesRegex(RuleError,'CART_EMPTY'):self.k.sale(OWNER,'BPR','s',[],[])
    def test_reopen_persistence(self):
        self.receive();s=self.sell();self.k.draft(OWNER,'BPR','d',{'qty':7});self.k.close();self.k=Kernel(self.path);self.assertEqual(self.k.stock('s1'),99000);self.assertEqual(self.n('invoices'),1);self.assertEqual(self.k.resume(OWNER,'BPR','d'),{'qty':7})
    def test_money_exact_rounding(self):self.assertEqual(amount(7500,850),6375);self.assertEqual(amount(500,1),1)
    def test_amount_limit(self):
        with self.assertRaisesRegex(RuleError,'INVALID_INTEGER'):amount(10**12,10**12)
    def test_audit_context(self):
        self.receive();self.sell();a=self.k.one("SELECT * FROM audit WHERE event='SALE_VALIDATED'");self.assertEqual((a['actor'],a['device'],a['store']),('owner','device-A','BPR'));self.assertTrue(a['reason']);self.assertTrue(a['at'])
    def test_same_operation_other_actor_denied(self):
        self.receive();self.sell();a=replace(OWNER,id='other')
        with self.assertRaisesRegex(RuleError,'OPERATION_SCOPE'):self.k.sale(a,'BPR','sale',[{'supply':'s1','qty':1000,'price':850}],[{'method':'CASH','amount':850}])
    def test_concurrent_last_unit(self):
        self.k.receive(OWNER,'BPR','r','s1',1000,1000,0,0,'Unité');barrier=threading.Barrier(2);results=[]
        def worker(i):
            k=Kernel(self.path);barrier.wait()
            try:k.sale(OWNER,'BPR','sale'+str(i),[{'supply':'s1','qty':1000,'price':850}],[{'method':'CASH','amount':850}]);results.append('OK')
            except RuleError as e:results.append(str(e))
            finally:k.close()
        threads=[threading.Thread(target=worker,args=(i,)) for i in range(2)]
        for t in threads:t.start()
        for t in threads:t.join(timeout=15)
        self.assertCountEqual(results,['OK','INSUFFICIENT_AVAILABLE_STOCK']);self.assertEqual(self.k.stock('s1'),0);self.assertEqual(self.n('invoices'),1)

if __name__=='__main__':unittest.main(verbosity=2)
