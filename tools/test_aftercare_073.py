from pathlib import Path
import re, sqlite3
MAIN=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=MAIN/'java/cm/multicommerce/client'
def test_aftercare_journal_scope_and_event_types():
 s=(SRC/'LocalCommerce.kt').read_text();f=s.split('fun changeLog(',1)[1].split('private fun validateSession',1)[0]
 clause=re.search(r'"AFTERCARE" -> "([^"]+)"',f)[1];query=re.search(r'"(SELECT rowid cursor[^"\n]+LIMIT 50)"',f)[1].replace('$eventFilter',clause)
 db=sqlite3.connect(':memory:');db.executescript((MAIN/'assets/schema.sql').read_text())
 for n,scope,day,event in [(1,'A','25','CUSTOMER_RETURN_ACCEPTED'),(2,'B','25','SALE_REFUNDED'),(3,'A','24','SALE_REFUNDED'),(4,'A','25','SALE_VALIDATED'),(5,'A','25','COMMERCIAL_CREDIT_ISSUED'),(6,'A','25','SALE_REFUNDED')]:
  db.execute('INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)',(str(n),'op','actor','OWNER','device',scope,'2026-11-'+day,'sale',event,'motif','{}','{}'))
 assert [row[1] for row in db.execute(query,('A',100,'2026-11-25','2026-11-25'))]==['6','5','1']
 assert [row[1] for row in db.execute(query,('A',5,'2026-11-25','2026-11-25'))]==['1']
def test_aftercare_permissions_and_original_command_paths():
 a=(SRC/'CommercialScreens.kt').read_text().split('fun SaleAftercareCard',1)[1].split('fun CommercialScreen',1)[0]
 assert all(a.count('repo.'+method+'(')==1 for method in ('returnSaleLine','creditSale','refundSale'))
 assert '"sale.return" in rights && returnable.isNotEmpty()' in a
 assert '"sale.refund" in rights && sale.getLong("refundable")>0' in a
 assert 'method(!sale.isNull("customer") && "customer.advance" in rights)' in a
 assert 'shareInvoicePdf' in a and 'val lines=returnable' in a
