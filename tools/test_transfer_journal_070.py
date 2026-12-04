from pathlib import Path
import sqlite3,re
ROOT=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=ROOT/'java/cm/multicommerce/client'
def test_transfer_filter_executes_scoped_production_sql():
 s=(SRC/'LocalCommerce.kt').read_text();f=s.split('fun changeLog(',1)[1].split('private fun validateSession',1)[0]
 clause=re.search(r'"TRANSFER" -> "([^"]+)"',f)[1];query=re.search(r'"(SELECT rowid cursor[^"\n]+LIMIT 50)"',f)[1].replace('$eventFilter',clause)
 db=sqlite3.connect(':memory:');db.executescript((ROOT/'assets/schema.sql').read_text())
 for n,scope,day,event in [(1,'A','25','TRANSFER_CANCELLED'),(2,'B','25','TRANSFER_CANCELLED'),(3,'A','24','TRANSFER_DISPATCHED'),(4,'A','25','CUSTOMER_STOCK_RESERVED'),(5,'A','25','TRANSFER_RECEIVED_AT_DESTINATION')]:
  db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',(str(n),'op','actor','OWNER','device',scope,'2026-11-'+day,'id',event,'motif','{}','{}'))
 assert [row[1] for row in db.execute(query,('A',100,'2026-11-25','2026-11-25'))]==['5','1']
 assert [row[1] for row in db.execute(query,('A',5,'2026-11-25','2026-11-25'))]==['1']
def test_transfer_cancellation_keeps_origin_state_revision_and_confirmation():
 s=(SRC/'LocalCommerce.kt').read_text().split('fun cancelStockTransfer',1)[1].split('fun dispatchStockTransfer',1)[0]
 assert s.index('checkRule(row["origin"]==actor.store')<s.index('releaseTransferReservation(')
 assert all(x in s for x in ('"REQUESTED","ACCEPTED"','==revision','nonblank(reason)','TRANSFER_CANCELLED'))
 ui=(SRC/'StockScreens.kt').read_text()
 assert ui.count('repo.cancelStockTransfer(')==1
 assert 'JourneyInfo(onClick=open)' in ui and 'onRemove={cancel(row)}' in ui
