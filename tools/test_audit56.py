from pathlib import Path
import unittest,tempfile,subprocess,re,json,hashlib,xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1];K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class Audit56(unittest.TestCase):
 def test_production_viewport_policy(self):
  with tempfile.TemporaryDirectory() as d:
   for cmd in [['javac','--release','17','-d',d,str(K/'ViewportPolicy.java'),str(ROOT/'tests-jvm/ViewportChecks.java')],['java','-cp',d,'ViewportChecks']]:
    p=subprocess.run(cmd,capture_output=True,text=True,timeout=30);self.assertEqual(0,p.returncode,p.stdout+p.stderr)
    if cmd[0]=='java':print(p.stdout.strip())
 def test_camera_does_not_mutate_business(self):
  s=(K/'FloorViewport.kt').read_text()
  for forbidden in ['LocalCommerce','repo.','onSavePosition','execute(','updateFloorTable','documentBytes']:self.assertNotIn(forbidden,s)
  for token in ['rememberSaveable(roomKey)','horizontalScroll(horizontal)','verticalScroll(vertical)','TransformOrigin(0f,0f)','ViewportPolicy.zoom','ViewportPolicy.fit','ViewportPolicy.center']:self.assertIn(token,s)
 def test_accessible_route_reuses_callbacks(self):
  s=(K/'FloorPlanScreens.kt').read_text().split('@Composable private fun FloorAccessibleList',1)[1]
  for token in ['onSeat(table,number)','onTable(table)','onSavePosition(table,x.toDouble(),y.toDouble())','heightIn(min=48.dp)','take(20)','valueRange=0f..1f']:self.assertIn(token,s)
  self.assertNotIn('repo.',s)
 def test_window_policy_wired(self):
  s=(K/'OpalineLayouts.kt').read_text();self.assertIn('ViewportPolicy.twoPanels',s);self.assertIn('ViewportPolicy.salePanels',s);self.assertIn('LocalOpalineWindowHeight provides maxHeight',(K/'OpalineComponents.kt').read_text());self.assertIn('ViewportPolicy.floorPanels',(K/'FloorPlanScreens.kt').read_text())
 def test_invoice_draft_keeps_original_revision(self):
  s=(K/'GovernanceScreens.kt').read_text()
  for t in ['val invoiceDraft=InvoiceProfileDraft()','invoiceDraft.clear()','var name by draft.name','val rev=draft.revision','!draft.dirty && draft.revision','if(draft.dirty)discard=true','refresh(true)']:self.assertIn(t,s)
 def test_document_cache_cleanup_before_repository_close(self):
  s=(K/'CommerceViewModel.kt').read_text();self.assertIn('try {repository.clearDocumentExports()} finally {repository.close()}',s)
  s=(K/'LocalCommerce.kt').read_text().split('internal fun clearDocumentExports()',1)[1].split('@Synchronized fun documentBytes',1)[0];self.assertIn('exports/documents',s);self.assertNotIn('attachments',s)
 def test_new_resources_exist_in_both_languages(self):
  a={e.attrib['name'] for e in ET.parse(ROOT/'android-client/app/src/main/res/values/strings_b56.xml').getroot()};b={e.attrib['name'] for e in ET.parse(ROOT/'android-client/app/src/main/res/values-en/strings_b56.xml').getroot()};self.assertEqual(a,b)
  for p in [K/'FloorViewport.kt',K/'FloorPlanScreens.kt',K/'GovernanceScreens.kt']:
   for name in re.findall(r'R.string.(b56_\w+)',p.read_text()):self.assertIn(name,a)
 def test_review_ledger_remains_exact(self):
  from command_integrity import commands,normalize_command
  m=commands((K/'LocalCommerce.kt').read_text());ledger=json.loads((ROOT/'evidence/AUDIT-B56/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/B56-TEST-REPAIR/reviewed-command-sha256.json').read_text())
  for n,h in ledger.items():self.assertEqual(h,hashlib.sha256(normalize_command(m[n]).encode()).hexdigest(),n)
