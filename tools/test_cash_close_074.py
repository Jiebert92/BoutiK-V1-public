import re,sqlite3
from pathlib import Path
MAIN=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=MAIN/'java/cm/multicommerce/client'

def test_cash_journal_scope():
 s=(SRC/'LocalCommerce.kt').read_text();f=s.split('fun changeLog(',1)[1].split('private fun validateSession',1)[0]
 clause=re.search(r'"CASH_SESSION" -> "([^"]+)"',f)[1];query=re.search(r'"(SELECT rowid cursor[^"\n]+LIMIT 50)"',f)[1].replace('$eventFilter',clause)
 db=sqlite3.connect(':memory:');db.executescript((MAIN/'assets/schema.sql').read_text())
 for n,scope,day,event in [(1,'A','25','CASH_OPENED'),(2,'B','25','CASH_CLOSED'),(3,'A','24','CASH_CLOSED'),(4,'A','25','SALE_REFUNDED'),(5,'A','25','CASH_CLOSED')]:
  db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',(str(n),'op','actor','OWNER','device',scope,'2026-11-'+day,'session',event,'motif','{}','{}'))
 assert [row[1] for row in db.execute(query,('A',100,'2026-11-25','2026-11-25'))]==['5','1']
 assert [row[1] for row in db.execute(query,('A',5,'2026-11-25','2026-11-25'))]==['1']

def test_cash_review_keeps_explicit_zero_and_repository_guard():
 s=(SRC/'CashCloseReview.kt').read_text();assert 'if(raw.isBlank())null' in s and 'it>=0L' in s and '(!mismatch || reason.isNotBlank())' in s
 assert 'repository.closeCash(op,sid,c[0],c[1],c[2],reason,c[3])' in (SRC/'MainActivity.kt').read_text()
 t=(SRC/'LocalCommerce.kt').read_text().split('fun closeCash(',1)[1].split('private fun validateSalePacks',1)[0]
 assert t.index('if(mismatch) nonblank(reason)') < t.index('INSERT INTO cash_closures')
