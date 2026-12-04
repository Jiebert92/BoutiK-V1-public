from pathlib import Path
import unittest,json
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class BrowseSourceTests(unittest.TestCase):
 def test_queries_read_only(self):
  q=json.loads((ROOT/'android-client/app/src/main/assets/browse_queries.json').read_text())
  self.assertEqual(2,len(q))
  for sql in q.values():self.assertTrue(sql.startswith('SELECT '));self.assertNotIn(';',sql)
 def test_page_permissions(self):
  s=(K/'LocalCommerce.kt').read_text()
  self.assertIn('auth("sale.read");validateBrowse',s)
  self.assertIn('auth("audit.read");validateBrowse',s)
 def test_page_bounds(self):
  s=(K/'LocalCommerce.kt').read_text()
  self.assertIn('query.length<=200',s);self.assertIn('before>0 && limit in 1..100',s)
 def test_old_screens_replaced(self):
  s=(K/'MainActivity.kt').read_text().split('                                4 -> {',1)[1].split('                                6 -> {',1)[0]
  self.assertNotIn('state.invoices.forEach',s);self.assertNotIn('state.audit.forEach',s)
  self.assertIn('CommerceQuery.Invoices(',s);self.assertIn('CommerceQuery.Audit(',s)
  queries=(K/'CommerceQuery.kt').read_text()
  self.assertIn('repository.browseInvoices(query,start,end,status,cursor)',queries)
  self.assertIn('repository.browseAudit(query,start,end,cursor)',queries)
if __name__=='__main__':unittest.main()
