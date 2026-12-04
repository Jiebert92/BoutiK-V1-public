from pathlib import Path
import unittest,json,hashlib
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class ReadSourceTests(unittest.TestCase):
 def test_existing_commands_unchanged(self):
  import re
  from command_integrity import normalize_repository
  source=normalize_repository((K/'LocalCommerce.kt').read_text())
  expected=json.loads((ROOT/'evidence/CP-FUNC07/previous-command-sha256.json').read_text())
  reviewed=json.loads((ROOT/'evidence/BLOC03/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/BLOC05/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/BLOC06/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/BLOC07/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/AUDIT-B56/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/B56-TEST-REPAIR/reviewed-command-sha256.json').read_text())
  for name,digest in expected.items():
   digest=reviewed.get(name,digest)
   m=re.search(r'    @Synchronized fun '+name+r'\(',source)
   end=re.search(r'\n    (?:@Synchronized |private |fun |override )',source[m.end():])
   body=source[m.start():m.end()+end.start()]
   from command_integrity import normalize_command
   self.assertEqual(digest,hashlib.sha256(normalize_command(body).encode()).hexdigest(),name)
 def test_shared_queries_read_only(self):
  queries=json.loads((ROOT/'android-client/app/src/main/assets/read_queries.json').read_text())
  self.assertEqual(4,len(queries))
  for sql in queries.values():
   self.assertTrue(sql.startswith('SELECT '));self.assertNotIn(';',sql)
 def test_history_permission_and_bounds(self):
  s=(K/'LocalCommerce.kt').read_text().split('fun stockHistory',1)[1].split('fun activityReport',1)[0]
  self.assertIn('auth("audit.read")',s);self.assertIn('limit in 1..100',s)
 def test_alerts_keep_stock_context(self):
  # Refonte : une alerte renvoie vers le stock (page 2) avec l'onglet et
  # le filtre qui correspondent à sa nature (stockOps.tab / focus).
  s=(K/'MainActivity.kt').read_text()
  self.assertIn('AlertPolicy.KIND_PENDING_RECEIPT -> {commerce.workspace.stockOps.tab=1;commerce.workspace.stockOps.focus="";commerce.workspace.navigateTo(2)}',s)
  self.assertIn('AlertPolicy.KIND_EXPIRED -> {commerce.workspace.stockOps.tab=0;commerce.workspace.stockOps.focus="EXPIRED";commerce.workspace.navigateTo(2)}',s)
  self.assertIn('AlertPolicy.KIND_QUARANTINE -> {commerce.workspace.stockOps.tab=0;commerce.workspace.stockOps.focus="QUARANTINE";commerce.workspace.navigateTo(2)}',s)
if __name__=='__main__':unittest.main()
