from pathlib import Path
import unittest,json
from command_integrity import commands
ROOT=Path(__file__).resolve().parents[1];K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class CommercialIntegrationTests(unittest.TestCase):
 def setUp(self):self.source=(K/'LocalCommerce.kt').read_text();self.methods=commands(self.source)
 def test_new_mutations_use_transaction_permission_wrapper(self):
  for n in ['saveCustomerProfile','customerAdvance','applyCustomerAdvance','creditRequest','decideCreditRequest','returnSaleLine','creditSale','refundSale','reserveCustomerStock','changeReservation','supplierAccountMove','saveWholesaleTier']:self.assertIn('return command(',self.methods[n],n)
 def test_v16_is_active(self):self.assertIn('EncryptedOpenHelper(ctx,name,25)',self.source);self.assertIn('if(oldVersion<7)add("commercial_schema.sql")',self.source)
 def test_cash_reconciliation_includes_signed_commercial_movements(self):self.assertIn('SELECT method,SUM(amount) value FROM all_commercial_cash WHERE session=?',self.source)
 def test_advance_application_does_not_create_cash(self):self.assertNotIn('commercialCash(',self.methods['applyCustomerAdvance']);self.assertNotIn('INSERT INTO payments',self.methods['applyCustomerAdvance'])
 def test_return_uses_original_line_amount(self):self.assertIn('CommercialPolicy.returnedAmount(line.getValue("amount")',self.methods['returnSaleLine']);self.assertNotIn('UPDATE invoices',self.methods['returnSaleLine'])
 def test_return_defaults_to_separate_control(self):self.assertIn('riskInsert(',self.methods['returnSaleLine']);self.assertIn('EXPIRED_NOT_SELLABLE',self.methods['returnSaleLine'])
 def test_credit_without_return_never_adds_stock(self):self.assertNotIn('stockMove(',self.methods['creditSale'])
 def test_refund_checks_entitlement_before_cash(self):s=self.methods['refundSale'];self.assertLess(s.index('COMMERCIAL_REFUND_EXCEEDED'),s.index('commercialCash('))
 def test_exception_requires_distinct_permission(self):self.assertIn('command("credit.approve"',self.methods['decideCreditRequest']);self.assertIn('creditExtra(approval,customerId)',self.methods['sale'])
 def test_reservation_releases_only_on_explicit_command(self):self.assertIn('status in setOf("CANCELLED","EXPIRED")',self.methods['changeReservation']);self.assertNotIn('AlarmManager',self.source)
 def test_reservation_deposit_not_double_counted(self):s=self.methods['sale'];self.assertIn('walletInsert(op,at,customerId!!,-advance,"APPLY"',s);self.assertIn('"advanceApplied" to advance',s)
 def test_sale_and_legacy_settlement_use_net_due(self):self.assertIn('val financial=commercialSale(saleId)',self.methods['settle']);self.assertIn('financial.getValue("due")',self.methods['settle'])
 def test_catalogue_not_overwritten_by_negotiation(self):s=self.methods['sale'];self.assertNotIn('UPDATE products',s);self.assertNotIn('UPDATE catalog_items',s);self.assertIn('"exactUnit"',s)
 def test_state_is_session_owned_and_cleared(self):s=(K/'CommerceWorkspaceState.kt').read_text();self.assertIn('val commercial=CommercialWorkspace()',s);self.assertIn('commercial.clear()',s)
 def test_share_is_explicit_android_chooser(self):s=(K/'CommercialScreens.kt').read_text();self.assertIn('Intent.ACTION_SEND',s);self.assertIn('Intent.createChooser',s)
 def test_legacy_invoice_browser_uses_current_net(self):s=json.loads((ROOT/'android-client/app/src/main/assets/browse_queries.json').read_text())['invoices'];self.assertIn('sale_balances',s);self.assertIn('s.due>0',s)
 def test_supplier_unknown_costs_are_visible(self):self.assertIn('"unknownPurchaseCount"',self.source);self.assertIn('purchase_amount IS NULL',self.source)
 def test_no_worker_mutation_of_compose_workspace(self):s=(K/'CommercialScreens.kt').read_text();self.assertNotIn('reason=reason);if(reservation==null)',s)
 def test_invoice_status_never_returns_negative_debt(self):
  s=self.methods['invoiceStatus'];self.assertIn('s.due FROM sale_balances',s);self.assertNotIn('"due" to total-paid',s)
 def test_shared_invoice_keeps_original_customer_label(self):
  s=(K/'CommercialScreens.kt').read_text();self.assertIn('val customer=invoice.opt("customer")',s);self.assertIn('is String -> customer.ifBlank',s)
 def test_shared_invoice_reads_original_quantity(self):
  s=(K/'CommercialScreens.kt').read_text();self.assertIn('if(line.has("qty")) line.getLong("qty")',s)
if __name__=='__main__':unittest.main()
