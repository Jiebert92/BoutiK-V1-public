from pathlib import Path
import subprocess
D=Path(__file__).resolve().parents[1]/'android-client/app/src/main/java/cm/multicommerce/client'
def test_production_state_matrix(tmp_path):
 p=tmp_path/'Probe.java';p.write_text('''import cm.multicommerce.client.ReservationLifecycle;
import java.util.Set;
class Probe { public static void main(String[] args) {
 String[] states={"CREATED","CONFIRMED","READY","CANCELLED","EXPIRED","REFUNDED","COLLECTED","UNKNOWN",null};
 var legal=Set.of("CREATED:CONFIRMED","CREATED:READY","CREATED:CANCELLED","CREATED:EXPIRED","CONFIRMED:READY","CONFIRMED:CANCELLED","CONFIRMED:EXPIRED","READY:CANCELLED","READY:EXPIRED","CANCELLED:REFUNDED","EXPIRED:REFUNDED");
 for(String a:states)for(String b:states)if(ReservationLifecycle.allows(a,b)!=legal.contains(a+":"+b))throw new AssertionError(a+":"+b);
}}''');subprocess.run(['javac','-d',str(tmp_path),str(D/'ReservationLifecycle.java'),str(p)],check=True);subprocess.run(['java','-cp',str(tmp_path),'Probe'],check=True)
def test_guard_precedes_wallet_and_stock_writes():
 s=(D/'LocalCommerce.kt').read_text();f=s.split('fun changeReservation',1)[1].split('private fun supplierBalance',1)[0];assert f.index('ReservationLifecycle.allows')<f.index('commercialCash')<f.index('stockMove');assert 'row.getValue("revision")' in f
 assert "'RESERVATION_STATUS_CHANGED','CUSTOMER_STOCK_RESERVED'" in s
