import re,sqlite3
from pathlib import Path
MAIN=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=MAIN/'java/cm/multicommerce/client'

def test_supervised_query_filters_store_own_session_and_closed():
    s=(SRC/'LocalCommerce.kt').read_text()
    b=s.split('fun supervisedCashSessions()',1)[1].split('fun closeCash(',1)[0]
    query=re.search(r'rows\("([^"]+)"',b)[1]
    db=sqlite3.connect(':memory:')
    for name in ('schema','cash_schema'):
        db.executescript((MAIN/'assets'/f'{name}.sql').read_text())
    for sid,store,actor,device in [('own','A','manager','here'),('other','A','seller','other'),('remote','A','manager','remote'),('cross','B','seller','other'),('closed','A','seller','here')]:
        db.execute('INSERT INTO cash_sessions VALUES(?,?,?,?,?,?,?)',(sid,store,actor,device,0,'op','2026-11-29'))
    db.execute('INSERT INTO cash_closures VALUES(?,?,?,?,?,?,?,?)',('id','closed','op','{}','{}','{}','','2026-11-29'))
    assert [row[0] for row in db.execute(query,('A','manager','here'))]==['other','remote']
    assert 'auth("cash.read");auth("cash.close");checkRule(supervisedCashAllowed()' in b
    close=s.split('fun closeCash(',1)[1].split('private fun validateSalePacks',1)[0]
    assert 's.store=? AND s.id=?' in close and 'checkRule(supervisedCashAllowed()' in close
    assert close.index('val e=expected(s)')<close.index('INSERT INTO cash_closures')

def test_personal_roles_not_reassignable_or_editable_as_shared():
    s=(SRC/'SecurityRepository.kt').read_text()
    assert '"CUSTOM-PERSONAL-$uid:$sid"' in s
    assert '!rid.startsWith("CUSTOM-PERSONAL-")' in s
    access=s.split('fun setAccess(',1)[1].split('fun setEnabled',1)[0]
    assert 'require(uid!=t.user)' in access
    assert '!role.startsWith("CUSTOM-PERSONAL-")' in access
    assert access.index('val before=')<access.index('tx {')<access.index('writeIndividualRole(')<access.index('tickets.revokeUser(uid)')

def test_funding_remains_store_scoped_and_excludes_negative_supplier_balances():
    s=(SRC/'LocalCommerce.kt').read_text()
    body=s.split('fun fundingView()',1)[1].split('fun openingCashAvailable',1)[0]
    assert 'auth("supplier.accounts")' in body
    assert 'WHERE store=? ORDER BY name,id",actor.store' in body
    assert 'if(due>0)' in body and 'Math.subtractExact(available,due)' in body
