import importlib.util
from pathlib import Path
import unittest,re,sqlite3,json
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
A=ROOT/'android-client/app/src/main/assets'
class CostIntegrationTests(unittest.TestCase):
 def test_schema_version_sixteen_and_upgrade(self):
  s=(K/'LocalCommerce.kt').read_text();self.assertIn('EncryptedOpenHelper(ctx,name,25)',s);self.assertIn('oldVersion in 1..24 && newVersion==25',s);self.assertIn('if(oldVersion<5)add("cost_schema.sql")',s)
 def test_literal_sql_prepares_and_bind_counts_match(self):
  from tree_sitter import Language,Parser
  import tree_sitter_kotlin
  db=sqlite3.connect(':memory:')
  for name in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql','catalog_schema.sql','cost_schema.sql','stock_schema.sql','commercial_schema.sql','sector_schema.sql','alert_schema.sql','floor_schema.sql','mode_schema.sql','order_schema.sql','photo_schema.sql','reference_schema.sql','units_schema.sql','category_thumb_schema.sql','international_schema.sql','floor_zones_schema.sql','floor_service_schema.sql','preparation_schema.sql','integrity_b12_schema.sql','governance_b34_schema.sql','transversal_v23_schema.sql','capital_v24_schema.sql','sale_cost_v25_schema.sql']:db.executescript((A/name).read_text())
  source=(K/'LocalCommerce.kt').read_bytes();parser=Parser(Language(tree_sitter_kotlin.language()));tree=parser.parse(source);tested=[]
  def walk(node):
   if node.type=='call_expression':
    args=next((c for c in node.named_children if c.type=='value_arguments'),None)
    if args:
     values=[c for c in args.named_children if c.type=='value_argument'];prefix=source[node.start_byte:args.start_byte].decode().strip()
     if values and prefix in ['rows','one','write','scalar','array']:
      text=source[values[0].start_byte:values[0].end_byte].decode()
      if text.startswith('"') and text.endswith('"') and '$' not in text:
       sql=json.loads(text);db.execute('EXPLAIN '+sql,[None]*sql.count('?'))
       if prefix!='array':self.assertEqual(sql.count('?'),len(values)-1,(node.start_point,sql))
       tested.append(sql)
   for child in node.named_children:walk(child)
  try:walk(tree.root_node);self.assertGreaterEqual(len(tested),160)
  finally:db.close()
 def test_new_mutations_use_existing_transaction_wrapper(self):
  from command_integrity import commands
  methods=commands((K/'LocalCommerce.kt').read_text())
  for name in ['addCostSource','allocateCompanyCost','voidCostSource','allocateDirectCost','publishLandedCost','publishCostReference','decideCostPrice','saveCostValuation','closeCostPeriod']:
   self.assertIn('return command("cost.',methods[name],name)
 def test_cost_reads_are_guarded(self):
  from command_integrity import commands
  methods=commands((K/'LocalCommerce.kt').read_text())
  for name in ['costView','costQuote','costObserved','costValuation','previewCostReference']:self.assertIn('auth("cost.read")',methods[name],name)
 def test_owner_rights_evolve_without_granting_seller(self):
  s=(K/'AccessPolicy.kt').read_text();seller=s.split('"SELLER" to setOf(',1)[1].split('"EMPLOYEE"',1)[0]
  self.assertNotIn('cost.',seller);self.assertIn('if(role=="OWNER")return AccessPolicy.permissions',(K/'SecurityRepository.kt').read_text())
 def test_company_targets_reauthorized_before_writes(self):
  s=(K/'LocalCommerce.kt').read_text().split('@Synchronized fun allocateCompanyCost(',1)[1].split('@Synchronized fun voidCostSource(',1)[0]
  self.assertLess(s.index('scopeAuthorizer!!.invoke'),s.index('sourceInsert(actor.store'))
 def test_company_total_not_counted_again_as_local_cf(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun operatingSources(',1)[1].split('@Synchronized fun previewCostReference',1)[0]
  self.assertIn('NOT EXISTS(SELECT 1 FROM cost_company_shares',s)
 def test_preview_freshness_checked_at_publication(self):
  self.assertIn('canonicalJson(previewCostReference(method,from,to,effective,landedBase))==expectedPreview',(K/'LocalCommerce.kt').read_text())
 def test_budget_and_actual_are_separate(self):
  self.assertIn('if(method=="BUDGET_ANNUAL")"BUDGET" else "ACTUAL"',(K/'LocalCommerce.kt').read_text())
  self.assertIn("s.nature=CASE WHEN v.method='BUDGET_ANNUAL'",(A/'cost_schema.sql').read_text())
 def test_no_payment_or_stock_write_in_cost_methods(self):
  s=(K/'LocalCommerce.kt').read_text().split('private fun costPeriod(',1)[1].split('private fun catalogItem(',1)[0]
  for table in ['payments','movements','cash_entries','account_entries']:self.assertNotIn('INSERT INTO '+table,s)
 def test_price_write_requires_explicit_publication(self):
  from command_integrity import commands
  methods=commands((K/'LocalCommerce.kt').read_text())
  self.assertNotIn('UPDATE catalog_items',methods['costQuote']);self.assertIn('auth("catalog.write")',methods['decideCostPrice'])
 def test_cost_state_purged_with_session(self):
  self.assertIn('costs.clear()',(K/'CommerceWorkspaceState.kt').read_text());self.assertIn('referenceDraft=null;quoteDraft=null;valuationDraft=null',(K/'CostScreens.kt').read_text())
 def test_ui_reuses_retained_viewmodel_and_read_requests(self):
  s=(K/'CostScreens.kt').read_text();self.assertIn('commerce.execute(work)',s);self.assertIn('CommerceQuery.CostReferencePreview',s);self.assertNotIn('LocalCommerce(',s)
 def test_commercial_reports_remain_reachable(self):
  # Refonte, chantier 9 : les rapports vivent sur la page 7 (« Rapports »,
  # activité commerciale exportable PDF/CSV) ; l'écran commercial (page 6)
  # et l'écran des coûts (page 15) restent atteignables.
  s=(K/'MainActivity.kt').read_text();self.assertIn('6 -> CommercialScreen(commerce)',s);self.assertIn('OpalinePageHeader("Rapports")',s);self.assertIn('CostScreen(commerce,security.state.overview?.stores',s)
 def test_all_kotlin_files_parse(self):
  from tree_sitter import Language,Parser
  import tree_sitter_kotlin
  # Limite connue de la grammaire tree-sitter-kotlin : ces 2 fichiers valides
  # (ils compilent — leur code est dans l'APK v52) ne se parsent pas
  # (lambda avec return@… dans AccessScreens.kt, objet de test dans
  # TestDatabaseFiles.kt). Ne pas modifier le code pour satisfaire le parseur.
  PARSE_ALLOWLIST={'TestDatabaseFiles.kt','AccessScreens.kt'}
  parser=Parser(Language(tree_sitter_kotlin.language()))
  for path in (ROOT/'android-client').rglob('*.kt'):
   if path.name in PARSE_ALLOWLIST:continue
   self.assertFalse(parser.parse(path.read_bytes()).root_node.has_error,path.name)
 def test_company_authorizer_is_narrow_and_normal_store_lock_is_unchanged(self):
  s=(K/'SecurityRepository.kt').read_text()
  normal=s.split('@Synchronized fun authorize(',1)[1].split('@Synchronized fun authorizeCostScope(',1)[0]
  self.assertIn('check(t.store==sid)',normal)
  scope=s.split('@Synchronized fun authorizeCostScope(',1)[1].split('private fun owner(',1)[0]
  self.assertIn('permission=="cost.company.write"',scope);self.assertIn('store(sid).company==store(t.store).company',scope)
  self.assertIn('permission in rights(role)',scope)
  self.assertIn('security.repository.authorizeCostScope(session.token,store,permission)',(K/'MainActivity.kt').read_text())
if __name__=='__main__':unittest.main()
