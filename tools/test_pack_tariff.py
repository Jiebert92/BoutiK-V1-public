from pathlib import Path
import subprocess,tempfile
D=Path(__file__).resolve().parents[1]/'android-client/app/src/main/java/cm/multicommerce/client'
def text(n):return (D/n).read_text(encoding='utf-8')
def test_amount_is_not_repriced_to_stock_at_validation():
 s=text('LocalCommerce.kt'); assert 'val value=lineTotals[l.supply]?.let {bounded(it)} ?: l.billAmount()' in s and 'lineTotals[l.supply] ?: l.billAmount()' in s
 assert 'part.tariff==tariff' in s and 'members.all {it.second.billed==shares[it.first.supply]}' in s
 assert 'line.billAmount()' in text('CommercialScreens.kt')
def test_service_quote_and_settlement_use_same_stored_price():
 assert 'expectedPackTariff' in text('PreparationScreens.kt') and 'expectedPackTariff' in text('LocalCommerce.kt')
 assert 'serviceBill(lines.map(::mapJson))' in text('LocalCommerce.kt') and text('SectorScreens.kt').count('serviceBill(')==3
 assert 'partial:$i:' in text('SalePresentation.kt') and 'remove("displayQty")' in text('SalePresentation.kt')
def test_real_allocator_preserves_total_for_stock_lots_and_seat_slices():
 code='''import cm.multicommerce.client.CostEngine;
import java.util.List;
class TariffProbe {
 static CostEngine.AllocationTarget target(String id,long q) {return new CostEngine.AllocationTarget(id,"stock",new CostEngine.Exact(q,1));}
 public static void main(String[] args) {
  var lots=CostEngine.allocate(17001,CostEngine.AllocationBasis.CUSTOM,List.of(target("a",10000),target("b",14000))).shares;
  if(lots.get("a")!=7084 || lots.get("b")!=9917 || lots.get("a")+lots.get("b")+2250!=19251)throw new AssertionError(lots);
  var seats=CostEngine.allocate(101,CostEngine.AllocationBasis.CUSTOM,List.of(target("one",1000),target("two",1000))).shares;
  if(seats.get("one")+seats.get("two")!=101 || Math.abs(seats.get("one")-seats.get("two"))!=1)throw new AssertionError(seats);
 }
}'''
 with tempfile.TemporaryDirectory() as tmp:
  f=Path(tmp)/'TariffProbe.java';f.write_text(code)
  subprocess.run(['javac','-d',tmp,str(D/'CostEngine.java'),str(f)],check=True)
  subprocess.run(['java','-cp',tmp,'TariffProbe'],check=True)
