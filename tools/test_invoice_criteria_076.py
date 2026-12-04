from pathlib import Path
import unittest

class InvoiceCriteriaTest(unittest.TestCase):
    def setUp(self):
        root=Path(__file__).resolve().parents[1]
        text=(root/'android-client/app/src/main/java/cm/multicommerce/client/MainActivity.kt').read_text()
        self.screen=text.split('OpalinePageHeader("Mes factures"',1)[1].split('                                5 -> {',1)[0]

    def test_refresh_uses_applied_criteria(self):
        refresh=self.screen.split('LaunchedEffect(refreshNeeded)',1)[1].split('OpalineField',1)[0]
        for field in ('query','start','end','status'):
            self.assertIn(f'applied.getString("{field}")',refresh)
        self.assertNotIn('invoiceSearch',refresh)

    def test_status_and_period_preserve_draft(self):
        self.assertIn('if(!busy)read(CommerceQuery.Invoices(invoicePage?.optString("query").orEmpty(),invoiceStart,invoiceEnd,key)) {result -> invoiceFilter=key;invoicePage=result}',self.screen)
        self.assertIn('CommerceQuery.Invoices(invoicePage?.optString("query").orEmpty(),start,end,invoiceFilter)',self.screen)
        self.assertIn('CommerceQuery.Invoices(invoiceSearch.trim(),invoiceStart,invoiceEnd,invoiceFilter)',self.screen)

    def test_reset_commits_after_success(self):
        self.assertIn('read(CommerceQuery.Invoices("","","","ALL")) { fresh ->',self.screen)
        self.assertIn('invoiceSearch="";invoiceStart="";invoiceEnd="";invoiceFilter="ALL";invoicePage=fresh',self.screen)
