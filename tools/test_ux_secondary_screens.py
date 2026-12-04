from pathlib import Path
K=Path(__file__).resolve().parents[1]/'android-client/app/src/main/java/cm/multicommerce/client'
def text(n):return (K/n).read_text(encoding='utf-8')
def test_catalog_keeps_thumbnail_resolution_and_details():
 s=text('CatalogScreens.kt').split('fun <T> CatalogPaged',1)[1].split('fun ',1)[0]
 assert all(x in s for x in ('rememberPhotoBitmap','ProductThumbs.resId','JourneyCompactRow','JourneyInfo {onSelect(item)}'))
def test_supplier_actions_preserve_command_and_permissions():
 s=text('CommercialScreens.kt').split('fun SuppliersScreen',1)[1]
 assert all(x in s for x in ('JourneyAdd','showArchived','repo.archiveCatalog','if("catalog.write" in rights)({archiveSupplier(supplier)})','if("buy.write" in rights)({supplierForm(supplier)})'))
def test_stock_rows_do_not_label_operation_as_information():
 s=text('StockScreens.kt').split('fun StockRows',1)[1]
 assert 'onOpen={onSelect(row)}' in s and 'JourneyInfo' not in s
