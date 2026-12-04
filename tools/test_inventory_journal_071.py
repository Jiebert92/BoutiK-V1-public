from pathlib import Path
import sqlite3,re
ROOT=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=ROOT/'java/cm/multicommerce/client'
def test_inventory_audit_query():
 s=(SRC/'LocalCommerce.kt').read_text();f=s.split('fun changeLog(',1)[1].split('private fun validateSession',1)[0]
 clause=re.search(r'"STOCKTAKE" -> "([^"]+)"',f)[1];query=re.search(r'"(SELECT rowid cursor[^"\n]+LIMIT 50)"',f)[1].replace('$eventFilter',clause)
 db=sqlite3.connect(':memory:');db.executescript((ROOT/'assets/schema.sql').read_text())
 for n,scope,day,event in [(1,'A','25','STOCKTAKE_STARTED'),(2,'B','25','STOCKTAKE_CLOSED'),(3,'A','24','STOCKTAKE_RECOUNTED'),(4,'A','25','TRANSFER_CANCELLED'),(5,'A','25','STOCKTAKE_CLOSED'),(6,'A','25','STOCKTAKE_LINE_SAVED')]:
  db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',(str(n),'op','actor','OWNER','device',scope,'2026-11-'+day,'id',event,'motif','{}','{}'))
 assert [row[1] for row in db.execute(query,('A',100,'2026-11-25','2026-11-25'))]==['6','5','1']
 assert [row[1] for row in db.execute(query,('A',5,'2026-11-25','2026-11-25'))]==['1']
def test_ui_differentiates_missing_from_zero_and_cancel_from_validate():
 s=(SRC/'StockScreens.kt').read_text();assert 'allLines.count {it.isNull("counted")}' in s and 'allLines.isNotEmpty() && remaining==0' in s
 assert s.count('repo.finishStocktake(op,id,revision,true,v[0])')==1
 assert 'repo.finishStocktake(op,id,revision,false,v[0])' in s
 repo=(SRC/'LocalCommerce.kt').read_text().split('fun finishStocktake',1)[1].split('fun stocktakeView',1)[0]
 assert repo.index('session["status"]=="DRAFT"') < repo.index('if(!cancel)')
