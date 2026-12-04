from pathlib import Path
import unittest,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class StructuredFormsTests(unittest.TestCase):
 def test_production_java_policy(self):
  with tempfile.TemporaryDirectory() as d:
   subprocess.run(['javac','-encoding','UTF-8','-d',d,str(K/'FormSectionPolicy.java'),str(ROOT/'tests-jvm/FormSectionPolicyTest.java')],check=True,capture_output=True,text=True,timeout=30)
   result=subprocess.run(['java','-cp',d,'cm.multicommerce.client.FormSectionPolicyTest'],check=True,capture_output=True,text=True,timeout=30)
   self.assertIn('PASS',result.stdout);print(result.stdout.strip())
 def test_catalog_uses_shared_structure(self):
  s=(K/'CatalogScreens.kt').read_text();self.assertIn('StructuredFields(editor.title,editor.fields.map {it.label},visible)',s)
 def test_operation_forms_use_shared_structure(self):
  self.assertIn('StructuredFields(spec.title,spec.labels)',(K/'MainActivity.kt').read_text())
 def test_specialized_sections(self):
  for name in ['CommercialCheckoutDialog.kt','CommercialScreens.kt','InternationalFields.kt','TransferDraft.kt','PurchaseWizard.kt','FloorServiceMoveDialog.kt']:
   self.assertIn('FormSubsection(', (K/name).read_text(),name)
  product=(K/'ProductQuickJourney.kt').read_text();self.assertIn('JourneyFrame(',product);self.assertIn('VisualVariantBuilder(',product)
 def test_parser_dependencies_are_pinned(self):
  s=(ROOT/'tools/requirements-transversal-tests.txt').read_text();self.assertIn('tree-sitter==',s);self.assertIn('tree-sitter-kotlin==',s)
 def test_ast_gates_cannot_silently_skip(self):
  s=(ROOT/'tools/test_cost_integration.py').read_text();self.assertNotIn('@unittest.skipUnless',s)
 def test_no_database_writes_in_renderer(self):
  s=(K/'StructuredForms.kt').read_text();self.assertNotIn('repository.',s);self.assertNotIn('execute(',s)
