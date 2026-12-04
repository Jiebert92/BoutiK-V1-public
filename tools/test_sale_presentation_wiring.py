from pathlib import Path
D=Path(__file__).resolve().parents[1]/'android-client/app/src/main/java/cm/multicommerce/client'
def text(n):return (D/n).read_text(encoding='utf-8')
def test_original_stock_and_commercial_projection_have_separate_snapshots():
 s=text('LocalCommerce.kt'); assert '"lines" to snapshotLines' in s and 'put("commercialLines",commercial)' in s and 'members.sumOf {it.second.stock}==part.expected' in s
 assert 'getLong("amount")' in text('SalePresentation.kt') and 'CostEngine.allocate(amount' in text('SalePresentation.kt')
def test_invoice_compatibility_and_rounding():
 s=text('InvoiceTemplates.kt');assert 'else invoice.catalogRows("lines")' in s and 'RoundingMode.UNNECESSARY' in s
 assert all('line.unitPriceLabel' in text(f) for f in ('InvoicePdf.kt','InvoiceScreens.kt'))
def test_basket_restore_remove_and_conversion_are_wired():
 s=text('MainActivity.kt'); assert all(x in s for x in ('catalogRows("packs")','dropPackSelections(cart,setOf(pack.group))','distinctBy {it.group}','Équivalent prélevé en stock'))
