from pathlib import Path
import sqlite3,re
ROOT=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=ROOT/'java/cm/multicommerce/client'
def text(n):return (SRC/n).read_text(encoding='utf-8')
def test_shared_card_and_access_rules():
 assert 'SaleFormatCard(pack,refs,busy' in text('SupplyJourney.kt') and 'SaleFormatCard(pack,refs,busy' in text('CatalogScreens.kt')
 assert 'packagingExpert && !archived' in text('CatalogScreens.kt')
 assert 'if(canWrite && !archived && deterministic)' in text('SaleFormatCard.kt')
 assert 'repository.archiveCatalog(op,"PACKAGING",id,!archived,v[0])' in text('CatalogScreens.kt')
def test_actual_audit_sql_filters_before_limit_and_preserves_store_and_cursor():
 src=text('LocalCommerce.kt').split('fun changeLog(',1)[1].split('private fun validateSession',1)[0]
 assert 'actor.role=="OWNER"' in src
 queries=re.findall(r'"(SELECT rowid cursor[^"\n]+)"',src)
 query=next(q for q in queries if 'LIMIT 50' in q)
 range_query=next(q for q in queries if 'LIMIT 51' in q)
 rule=re.search(r'"TARIFF" -> "([^"]+)"',src)[1]
 db=sqlite3.connect(':memory:');db.executescript((ROOT/'assets/schema.sql').read_text())
 def add(i,store,day,event):
  db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',(str(i),'op','actor','OWNER','device',store,day+'T00:00:00Z','id',event,'motif','{}','{}'))
 for i in range(60):add(i,'A','2026-11-25','SALE_PACKAGE_TARIFF_CHANGED')
 add(60,'B','2026-11-25','SALE_PACKAGE_TARIFF_CHANGED');add(61,'A','2026-11-24','SALE_PACKAGE_TARIFF_CHANGED');add(62,'A','2026-11-25','CATALOG_ARCHIVE_CHANGED')
 query=query.replace('$eventFilter',rule)
 first=db.execute(query,('A',100,'2026-11-25','2026-11-25')).fetchall()
 second=db.execute(query,('A',first[-1][0],'2026-11-25','2026-11-25')).fetchall()
 assert [row[1] for row in first+second]==list(map(str,range(59,-1,-1)))
 range_rows=db.execute(range_query.replace('$eventFilter',rule),('A',100,'2026-11-25','2026-11-25','2026-11-25','2026-11-25','','','','','','','')).fetchall()
 assert len(range_rows)==51 and range_rows[0][1]=='59' and range_rows[-1][1]=='9'
