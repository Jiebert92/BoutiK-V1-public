import re
import sqlite3
from pathlib import Path
import pytest

MAIN=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=MAIN/'java/cm/multicommerce/client'


def test_production_daily_query_and_expected_sql_are_scoped():
    s=(SRC/'LocalCommerce.kt').read_text()
    body=s.split('fun dailyCashExpenses(',1)[1].split('fun payOperatingExpense(',1)[0]
    query=re.search(r'val query="(FROM all_commercial_cash[^"\n]+)"',body)[1]
    expected=re.search(r'"(SELECT method,SUM\(amount\) value FROM all_commercial_cash[^"\n]+)"',s)[1]
    db=sqlite3.connect(':memory:')
    for name in ['schema','cash_schema','commercial_schema','cost_schema','governance_b34_schema','integrity_b12_schema']:
        db.executescript((MAIN/'assets'/f'{name}.sql').read_text())
    db.execute('PRAGMA foreign_keys=ON')
    day='2026-11-29'
    with db:
        for store,sid,expense in [('A','one',3000),('A','two',6000),('B','three',9000)]:
            op='op-'+sid
            for operation in (op,'close-'+sid,'sale-'+sid):
                db.execute('INSERT INTO operations VALUES(?,?,?,?,?,?,?)',(operation,store,'worker','device','fp','{}',day))
            db.execute('INSERT INTO cash_sessions VALUES(?,?,?,?,?,?,?)',(sid,store,'worker','device',20000,op,day))
            eid='daily:'+op
            source='expense:'+eid
            db.execute('INSERT INTO cost_sources(store,id,source_key,classification,label,amount,period_from,period_to,document_ref,actor,at,reason,nature) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)',(store,source,source,'OPERATING','Transport',expense,day,day,'','worker',day,'Motif','ACTUAL'))
            db.execute('INSERT INTO operating_expenses VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)',(store,eid,None,day,'Transport',expense,day,day,source,'','worker',day,op))
            pay='pay:'+op
            db.execute('INSERT INTO operating_payments VALUES(?,?,?,?,?,?,?,?,?)',(store,pay,eid,expense,'CASH',day,'worker',day,op))
            db.execute('INSERT INTO treasury_entries VALUES(?,?,?,?,?,?,?,?,?,?,?)',(eid,store,sid,'CASH',-expense,'OPERATING_PAYMENT',pay,'worker',day,'Motif',op))
    assert db.execute('SELECT COALESCE(SUM(-c.amount),0) '+query,('A','one')).fetchone()==(3000,)
    assert db.execute('SELECT COALESCE(SUM(-c.amount),0) '+query,('B','one')).fetchone()==(0,)
    assert 20000+dict(db.execute(expected,('one',)))['CASH']==17000
    assert db.execute('SELECT classification,amount FROM cost_sources WHERE store=? AND id=?',('A','expense:daily:op-one')).fetchone()==('OPERATING',3000)
    with db:
        db.execute('INSERT INTO cash_closures VALUES(?,?,?,?,?,?,?,?)',('closure','one','close-one','{"CASH":17000}','{"CASH":16000}','{"CASH":-1000}','Écart',day))
    with pytest.raises(sqlite3.IntegrityError):
        with db:
            db.execute('INSERT INTO treasury_entries VALUES(?,?,?,?,?,?,?,?,?,?,?)',('late','A','one','CASH',-500,'OPERATING_PAYMENT','late','worker',day,'Motif','op-one'))


def test_shared_guard_and_owner_alert_lifecycle():
    s=(SRC/'LocalCommerce.kt').read_text()
    guard=s.split('private fun commercialCash(',1)[1].split('@Synchronized fun',1)[0]
    assert guard.index('expected(cash).getLong(method)>=-amount')<guard.index('INSERT INTO treasury_entries')
    daily=s.split('fun recordDailyCashExpense(',1)[1].split('fun dailyCashExpenses(',1)[0]
    assert 'command("cash.use"' in daily and 'cash["id"]==session' in daily
    assert 'actor.role=="OWNER" && allowed("cash.read")' in s
    assert '!it.startsWith("cash-variance-")' in s


def test_pin_is_validated_before_the_shared_transaction():
    s=(SRC/'SecurityRepository.kt').read_text().split('fun changePassword(',1)[1].split('private fun replacePassword',1)[0]
    assert s.index('verifyPassword(user,current)')<s.index('AccessPolicy.pin(pin)')<s.index('tx {')
    assert s.index('replacePassword(t.user,next,false)')<s.index('UPDATE users SET pin_salt=')
