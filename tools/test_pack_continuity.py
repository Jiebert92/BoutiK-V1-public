from pathlib import Path
D=Path(__file__).resolve().parents[1]/'android-client/app/src/main/java/cm/multicommerce/client'
def text(n):return (D/n).read_text(encoding='utf-8')
def test_reservation_validates_before_freezing_and_reuses_committed_snapshot():
 s=text('LocalCommerce.kt'); reserve=s.split('fun reserveCustomerStock',1)[1].split('private fun reservation(',1)[0]
 assert reserve.index('validateSalePacks(frozen)') < reserve.index('INSERT INTO customer_reservations')
 assert 'put("packSelections"' in reserve and 'SELECT result FROM operations WHERE store=? AND id=?' in s
 assert 'grouped=grouped.map {it.copy(packs=commercial[it.supply].orEmpty())}' in s
 assert 'if(reservationId==null && servedOrders.isEmpty())validateSalePacks(grouped)' in s

def test_service_projection_is_based_on_paid_order_selection_not_client_input():
 s=text('LocalCommerce.kt'); assert 'commercial.copy(stock=qty/pieces,billed=bills?.getValue(id)).jsonValue()' in s
 assert 'grouped=mergeSaleCart(frozen)' in s
 assert 'parts.sumOf {it.stock}==parts.first().expected' in text('SalePresentation.kt')
 assert 'servicePack(order)' in s and '"salePackagingIds"' in s
 assert 'SearchCreateChoice("Conditionnement"' in text('PreparationScreens.kt')

def test_checkout_does_not_discard_merged_slices():
 s=text('CommercialScreens.kt'); assert 'packs=group.flatMap {it.packs}' in s and 'it.catalogRows("packs")' in s
