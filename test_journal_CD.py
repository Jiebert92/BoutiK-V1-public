from pathlib import Path
import sqlite3, re, json
root = Path(__file__).resolve().parent
main = root / 'android-client/app/src/main'
source = next(main.rglob('LocalCommerce.kt')).read_text()
schema = next(m.group() for p in main.rglob('*') if p.is_file() and p.suffix in ('.sql', '.kt') if (m := re.search(r'CREATE TABLE IF NOT EXISTS audit\([^\n]+?\);', p.read_text(errors='ignore'))))
query = re.search(r'val data=rows\("(SELECT rowid AS cursor[^\"]+)"', source)[1]
with sqlite3.connect(':memory:') as db:
    db.execute(schema)
    fixtures = [('cancel','A','ORDER_STATUS_CHANGED',{'status':'CANCELLED'}),('normal','A','ORDER_STATUS_CHANGED',{'status':'CONFIRMED'}),('partial','A','ORDER_REMAINDER_CANCELLED',{'status':'CLOSED'}),('restore','A','CATALOG_ARCHIVE_CHANGED',{'archived':False}),('archive','A','CATALOG_ARCHIVE_CHANGED',{'archived':True}),('other-shop','B','CUSTOMER_ARCHIVED',{}),('client','A','CUSTOMER_ARCHIVED',{}),('refund','A','SALE_REFUNDED',{})]
    for id_,store,event,after in fixtures:
        db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',(id_,'op','user','OWNER','device',store,'2026-01-01',id_,event,'test','{}',json.dumps(after)))
    found = [row[1] for row in db.execute(query, ('A','250'))]
    assert found == ['refund','client','archive','partial','cancel'], found
    assert [row[1] for row in db.execute(query, ('A','1'))] == ['refund']
    assert [row[1] for row in db.execute(query, ('B','250'))] == ['other-shop']
    assert not list(db.execute(query, ('C','250')))
print('SQLite: filtering, store isolation, sorting, limit and empty state passed.')
