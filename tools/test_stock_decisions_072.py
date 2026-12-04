import re,sqlite3
from pathlib import Path
MAIN=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=MAIN/'java/cm/multicommerce/client'

def test_production_risk_queries_keep_quantities_isolated():
 s=(SRC/'LocalCommerce.kt').read_text();sql=re.search(r'val reservedForRisks=scalar\("([^"]+)"',s)[1];decided=re.search(r'val decided=scalar\("(SELECT COALESCE\(SUM\(quantity\),0\) FROM stock_risk_decisions WHERE risk=\?)"',s)[1]
 db=sqlite3.connect(':memory:');schema=(MAIN/'assets/stock_schema.sql').read_text()
 for name in ('stock_risks','stock_risk_decisions'):db.execute(re.search(rf'CREATE TABLE IF NOT EXISTS {name}\([^\n]+',schema)[0])
 # Only columns needed by the queries are populated; remaining required fields are filled by table metadata.
 def insert(name,values):
  cols=[x[1] for x in db.execute(f'PRAGMA table_info({name})')];db.execute(f"INSERT INTO {name} VALUES({','.join('?' for _ in cols)})",tuple(values.get(k,'x') for k in cols))
 for rid,store,sku,q in [('r1','A','s1',8000),('r2','A','s1',4000),('r3','B','s1',2000),('r4','A','s2',9000)]:insert('stock_risks',dict(id=rid,store=store,supply=sku,quantity=q,kind='DAMAGE'))
 insert('stock_risk_decisions',dict(id='d1',risk='r1',quantity=3000,outcome='LOSS'))
 assert db.execute(sql,('A','s1')).fetchone()==(9000,)
 assert db.execute(sql,('B','s1')).fetchone()==(2000,)
 assert db.execute(decided,('r1',)).fetchone()==(3000,)
 risk=s.split('fun decideStockRisk',1)[1];assert risk.index('qty<=row.getValue("quantity")')<risk.index('INSERT INTO stock_risk_decisions')
 pending=s.split('fun resolvePending',1)[1];assert pending.index('quantity<=before-reservedForRisks')<pending.index('INSERT INTO movements')

def test_stock_decisions_filter_and_access():
 s=(SRC/'LocalCommerce.kt').read_text(); ui=(SRC/'StockScreens.kt').read_text()
 assert all(e in re.search(r'"STOCK_DECISION" -> "([^"]+)"',s)[1] for e in ('STOCK_RISK_DECIDED','PENDING_RESOLVED','QUARANTINE_RELEASED'))
 assert 'JourneyInfo {ui.result=risk}' in ui and 'if("stock.risk.decide" in rights)JourneyActions' in ui
 assert 'sel.getString("risk")' in ui
