from pathlib import Path
import re,sqlite3,json,hashlib,xml.etree.ElementTree as ET,subprocess,sys
root=Path(__file__).parent;p=root/'android-client';src=p/'app/src/main/java/cm/multicommerce/client'
report={"android_compiled":False,"apk_generated":False,"native_tests_executed":False,"static_checks":[]}
db=sqlite3.connect(':memory:');db.execute('PRAGMA foreign_keys=ON')
for name in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql']:
 asset=p/'app/src/main/assets'/name
 assert asset.read_bytes()==(root/'risk-prototype'/name).read_bytes()
 for line in asset.read_text().splitlines():
  if line.strip() and not line.startswith('--') and not line.startswith('PRAGMA'):db.execute(line)
for name in ['catalog_schema.sql','cost_schema.sql','stock_schema.sql','commercial_schema.sql','sector_schema.sql']:
 asset=p/'app/src/main/assets'/name
 for line in asset.read_text().splitlines():
  if line.strip() and not line.startswith('--') and not line.startswith('PRAGMA'):db.execute(line)
report['static_checks'].append('Shared SQL assets identical; line-by-line schema initialization succeeds')
queries=re.findall(r'(?:rows|one|scalar|write)\("([^"\n]+)"',(src/'LocalCommerce.kt').read_text())
static=[sql for sql in queries if '$' not in sql]
for sql in static:db.execute('EXPLAIN '+sql,[None]*sql.count('?'))
report['native_sql_statements_prepared']=len(static)
report['native_sql_statements_templated']=len(queries)-len(static)
read_queries=json.loads((p/'app/src/main/assets/read_queries.json').read_text())
for sql in read_queries.values():db.execute('EXPLAIN '+sql,[None]*sql.count('?'))
report['native_read_queries_prepared']=len(read_queries)
browse_queries=json.loads((p/'app/src/main/assets/browse_queries.json').read_text())
for sql in browse_queries.values():db.execute('EXPLAIN '+sql,[None]*sql.count('?'))
report['native_browse_queries_prepared']=len(browse_queries)

for f in p.rglob('*.xml'):ET.parse(f)
report['static_checks'].append('Android XML resources parse')
source='\n'.join(f.read_text() for f in src.glob('*.kt'))
refs=set(re.findall(r'R\.drawable\.(\w+)',source));assets={f.stem for f in (p/'app/src/main/res/drawable').iterdir()};assert refs<=assets,(refs-assets)
report['static_checks'].append('Referenced drawable resources exist')
assert not re.search(r'import\s+android\.webkit|\bWebView\s*\(',source)
assert 'android.permission.INTERNET' not in (p/'app/src/main/AndroidManifest.xml').read_text()
report['static_checks'].append('No WebView; no network permission')
sha=hashlib.sha256((root/'design/Opaline_6_Apparences_CP-OP11.html').read_bytes()).hexdigest();assert sha=='ff953c4be409074068d2eac5b52f0100ecbfc23feb86d6ef93f8b8761e44820a'
report['frozen_html_sha256']=sha
report['native_tests_supplied']=sum(len(re.findall(r'@Test\b',f.read_text())) for f in (p/'app/src/androidTest').rglob('*.kt'));report['native_unit_tests_supplied']=sum(len(re.findall(r'@Test\b',f.read_text())) for f in (p/'app/src/test').rglob('*.kt'))
result=subprocess.run([sys.executable,'-m','unittest','discover','-v'],cwd=root/'risk-prototype',capture_output=True,text=True)
(root/'tests-python-sqlite.log').write_text(result.stdout+result.stderr)
assert result.returncode==0,result.stderr
m=re.search(r'Ran (\d+) tests',result.stderr);report['python_sqlite_tests_passed']=int(m.group(1))
(root/'evidence/CP-AUDIT01/static-validation.json').write_text(json.dumps(report,indent=2,ensure_ascii=False))
print(json.dumps(report,ensure_ascii=False))
