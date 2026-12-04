"""CP-CONST02: cash session risk prototype; no real authentication or payments."""
from pathlib import Path
from kernel import Kernel, require, integer, text, canonical, ident
METHODS=('CASH','MOBILE_MONEY','CARD')
class CashKernel(Kernel):
    def __init__(self,*args,**kwargs):
        super().__init__(*args,**kwargs)
        self.db.executescript(Path(__file__).with_name('cash_schema.sql').read_text())
    def active_cash(self,a,store):
        return self.one('SELECT s.* FROM cash_sessions s WHERE s.actor=? AND s.device=? AND s.store=? AND NOT EXISTS(SELECT 1 FROM cash_closures c WHERE c.session=s.id)',(a.id,a.device,store))
    def execute(self,a,store,permission,op,payload,work):
        if permission in ('sale.validate','payment.receive'):
            base_work=work
            def work(at):
                self.authorize(a,store,'cash.use')
                session=self.active_cash(a,store)
                require(session is not None,'CASH_SESSION_REQUIRED')
                result=base_work(at)
                for pay in self.rows('SELECT * FROM payments WHERE op=?',(op,)):
                    self.db.execute('INSERT INTO cash_entries VALUES(?,?,?,?,?,?)',(ident(),session['id'],pay['id'],pay['method'],pay['amount'],op))
                return result
        return super().execute(a,store,permission,op,payload,work)
    def open_cash(self,a,store,op,opening):
        integer(opening)
        def work(at):
            require(self.active_cash(a,store) is None,'CASH_ALREADY_OPEN')
            sid='CASH-'+ident()
            self.db.execute('INSERT INTO cash_sessions VALUES(?,?,?,?,?,?,?)',(sid,store,a.id,a.device,opening,op,at))
            self.log(a,store,op,at,sid,'CASH_OPENED','Fonds initial déclaré',{}, {'opening':opening})
            return {'session':sid,'opening':opening}
        return self.execute(a,store,'cash.open',op,[opening],work)
    def cash_expected(self,a,store,sid):
        self.authorize(a,store,'cash.read')
        s=self.one('SELECT * FROM cash_sessions WHERE id=?',(sid,));require(s is not None,'CASH_UNKNOWN')
        require(s['store']==store and s['actor']==a.id and s['device']==a.device,'CASH_SCOPE_FORBIDDEN')
        result={m:0 for m in METHODS};result['CASH']=s['opening']
        for row in self.rows('SELECT method,SUM(amount) value FROM cash_entries WHERE session=? GROUP BY method',(sid,)):result[row['method']]+=row['value']
        return result
    def close_cash(self,a,store,op,sid,counted,reason=''):
        require(isinstance(counted,dict) and set(counted)==set(METHODS),'COUNT_ALL_METHODS')
        for v in counted.values():integer(v)
        require(isinstance(reason,str) and len(reason)<=500,'INVALID_TEXT')
        def work(at):
            s=self.active_cash(a,store);require(s is not None and s['id']==sid,'CASH_NOT_OPEN')
            expected=self.cash_expected(a,store,sid);diff={m:counted[m]-expected[m] for m in METHODS}
            if any(diff.values()):text(reason)
            result={'session':sid,'expected':expected,'counted':counted,'differences':diff,'alert_required':any(diff.values())}
            self.db.execute('INSERT INTO cash_closures VALUES(?,?,?,?,?,?,?,?)',(ident(),sid,op,canonical(expected),canonical(counted),canonical(diff),reason,at))
            self.log(a,store,op,at,sid,'CASH_CLOSED',reason or 'Clôture sans écart',expected,result)
            return result
        return self.execute(a,store,'cash.close',op,[sid,counted,reason],work)
