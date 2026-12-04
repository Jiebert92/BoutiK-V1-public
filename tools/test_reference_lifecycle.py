from pathlib import Path
import re,sqlite3
D=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
def test_reference_archive_uses_scoped_update_and_preserves_identity():
 s=(D/'java/cm/multicommerce/client/LocalCommerce.kt').read_text(); block=s.split('fun ownerSetReferenceStatus',1)[1].split('fun saveReferenceChoice',1)[0]
 sql=re.search(r'"(UPDATE reference_choices SET active=[^"]+)"',block)[1]
 creation=next(line for p in (D/'assets').glob('*.sql') for line in p.read_text().splitlines() if re.search(r'CREATE TABLE IF NOT EXISTS reference_choices\(',line));db=sqlite3.connect(':memory:');db.execute(creation)
 for store in ('A','B'):db.execute('INSERT INTO reference_choices VALUES(?,?,?,?,?,?,?,?)',(store,'VALUE','@SUPPLIER_TYPE','Grossiste',1,0,'owner','date'))
 args=('owner','now','A','VALUE','@SUPPLIER_TYPE','Grossiste');db.execute(sql,(0,*args));assert db.execute('SELECT store,active,revision FROM reference_choices ORDER BY store').fetchall()==[('A',0,1),('B',1,0)]
 db.execute(sql,(1,*args));assert db.execute('SELECT active,revision FROM reference_choices WHERE store=?',('A',)).fetchone()==(1,2)
 assert all(x in block for x in ('OWNER_REQUIRED','REFERENCE_REVISION','REFERENCE_REMOVED','REFERENCE_RESTORED','nonblank(reason)','managedReferenceParent(parent)'))
def test_reference_panel_reuses_shared_components():
 s=(D/'java/cm/multicommerce/client/ReferenceCatalog.kt').read_text();assert all(x in s for x in ('JourneyAdd','JourneyCompactRow','JourneyInfo','JourneyActions','ownerSetReferenceStatus','ownerRemoveReferenceChoice','take(20)'))
