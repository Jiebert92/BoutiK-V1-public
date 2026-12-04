from source_resources import source_with_strings
from pathlib import Path
import unittest,json
ROOT=Path(__file__).resolve().parents[1];K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class StockIntegrationTests(unittest.TestCase):
 def test_v16_schema_is_active(self):
  s=source_with_strings(K/'LocalCommerce.kt');self.assertIn('EncryptedOpenHelper(ctx,name,25)',s);self.assertIn('oldVersion in 1..24 && newVersion==25',s);self.assertIn('if(oldVersion<6)add("stock_schema.sql")',s)
 def test_new_mutations_use_transaction_permission_wrapper(self):
  from command_integrity import commands
  methods=commands(source_with_strings(K/'LocalCommerce.kt'))
  for name in ['isolateStock','decideStockRisk','isolateExpiredStock','locateStock','initializeStock','requestStockTransfer','respondStockTransfer','cancelStockTransfer','dispatchStockTransfer','receiveStockTransfer','reportTransitIncident','startStocktake','saveStocktakeLine','finishStocktake']:
   self.assertIn('return command(',methods[name],name)
 def test_transfer_targets_require_narrow_authorization(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun transferTargets(',1)[1].split('@Synchronized fun requestStockTransfer(',1)[0]
  self.assertLess(s.index('transferAuthorizer!!.invoke'),s.index('SELECT i.product'))
 def test_transfer_scope_does_not_weaken_normal_authorization(self):
  s=source_with_strings(K/'SecurityRepository.kt');scope=s.split('@Synchronized fun authorizeTransferScope(',1)[1].split('private fun owner(',1)[0]
  self.assertIn('setOf("stock.transfer.send","stock.transfer.receive")',scope);self.assertIn('store(sid).company==store(t.store).company',scope);self.assertIn('permission in rights(role)',scope)
  self.assertIn('security.repository.authorizeTransferScope(session.token,store,permission)',source_with_strings(K/'MainActivity.kt'))
 def test_risk_decision_precedes_pending_debit(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun decideStockRisk(',1)[1].split('@Synchronized fun isolateExpiredStock(',1)[0]
  self.assertLess(s.index('INSERT INTO stock_risk_decisions'),s.index('"TO_DECIDE",-qty'))
 def test_expiry_does_not_confirm_loss(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun isolateExpiredStock(',1)[1].split('@Synchronized fun locateStock(',1)[0]
  self.assertIn('"lossConfirmed" to false',s);self.assertNotIn('INSERT INTO stock_risk_decisions',s)
 def test_fresh_without_date_never_automatically_discarded(self):
  s=(K/'StockPolicy.java').read_text();self.assertIn('date!=null&&!date.isEmpty()',s)
 def test_initialization_requires_empty_store(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun initializeStock(',1)[1].split('private fun transferRow(',1)[0]
  self.assertIn('SELECT COUNT(*) FROM movements WHERE store=?',s);self.assertIn('STOCK_ALREADY_INITIALIZED',s)
 def test_transfer_never_overwrites_destination_price(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun requestStockTransfer(',1)[1].split('private fun stocktakeRow(',1)[0]
  self.assertNotIn('UPDATE catalog_items',s);self.assertNotIn('UPDATE products',s);self.assertIn('"originCost" to originCost',s)
 def test_transfer_remaining_accounts_for_incidents(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('private fun transferRemaining(',1)[1].split('private fun transferUpdate(',1)[0]
  self.assertIn('stock_transfer_receipts',s);self.assertIn('stock_transfer_incidents',s)
 def test_legacy_counts_now_open_risk_cases(self):
  from command_integrity import commands
  methods=commands(source_with_strings(K/'LocalCommerce.kt'))
  for name in ['countStock','finishInventory']:self.assertIn('riskInsert(',methods[name]);self.assertIn('auth("stock.risk.decide")',methods[name])
 def test_stocktake_rejects_movement_conflict_before_writes(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun finishStocktake(',1)[1].split('@Synchronized fun stocktakeView(',1)[0]
  self.assertLess(s.index('STOCKTAKE_RECOUNT_REQUIRED'),s.index('stockMove('));self.assertIn('STOCKTAKE_PENDING_DECISION_REQUIRED',s)
 def test_stock_state_is_session_owned_and_cleared(self):
  s=source_with_strings(K/'CommerceWorkspaceState.kt');self.assertIn('val stockOps=StockWorkspace()',s);self.assertIn('stockOps.clear()',s)
  s=source_with_strings(K/'StockScreens.kt');self.assertIn('transferDraft?.clear()',s);self.assertIn('form?.clear()',s)
 def test_ui_routes_and_legacy_consultation_preserved(self):
  # La consultation détaillée survit comme fiche produit ouverte depuis
  # un lot (« Voir la fiche du produit », chantier 2 ter).
  s=source_with_strings(K/'MainActivity.kt');self.assertIn('StockOperationsScreen(commerce,security.state.overview?.stores',s)
  s=source_with_strings(K/'StockScreens.kt');self.assertIn('Text("Voir la fiche du produit")',s);self.assertIn('Fiche du produit',s)
 def test_fefo_does_not_sell_or_change_valuation(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun stockFefo(',1)[1].split('@Synchronized fun initializeStock(',1)[0]
  self.assertIn('"valuationMethodChanged" to false',s);self.assertNotIn('write(',s)
 def test_cost_data_redacted_for_stock_only_readers(self):
  s=source_with_strings(K/'LocalCommerce.kt').split('@Synchronized fun stockOperationsView(',1)[1].split('private fun costPeriod(',1)[0]
  self.assertIn('if(!allowed("cost.read"))it.remove("cost_json")',s);self.assertIn('if(allowed("cost.read"))one("SELECT * FROM stock_transfer_costs',s)
if __name__=='__main__':unittest.main()
