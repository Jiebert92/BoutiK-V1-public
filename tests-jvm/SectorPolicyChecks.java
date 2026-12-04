import cm.multicommerce.client.SectorPolicy;
import java.util.*;
public class SectorPolicyChecks {
 static int count=0;
 static void eq(Object expected,Object actual){if(!expected.equals(actual))throw new AssertionError(expected+" != "+actual);count++;}
 static void denied(Runnable work){try{work.run();}catch(IllegalArgumentException|ArithmeticException e){count++;return;}throw new AssertionError("Expected rejection");}
 public static void main(String[] args){
  eq(500L,SectorPolicy.remainder(1000,400,100));denied(()->SectorPolicy.remainder(1000,1001,0));denied(()->SectorPolicy.remainder(1000,500,501));denied(()->SectorPolicy.remainder(0,0,0));
  eq("123456789012345",SectorPolicy.identity("IMEI","123456789012345",""));eq("SER",SectorPolicy.identity("SERIAL","","SER"));eq("123456789012345 SER",SectorPolicy.identity("BOTH","123456789012345","SER"));eq("N/A",SectorPolicy.identity("NA","",""));
  denied(()->SectorPolicy.identity("IMEI","123",""));denied(()->SectorPolicy.identity("IMEI","abcdefghijklmno",""));denied(()->SectorPolicy.identity("SERIAL","",""));denied(()->SectorPolicy.identity("NA","123456789012345",""));denied(()->SectorPolicy.identity("UNKNOWN","",""));
  SectorPolicy.conservation("DATE","2027-01-01","");count++;SectorPolicy.conservation("PHYSICAL","","2027-01-01");count++;SectorPolicy.conservation("NA","","");count++;
  denied(()->SectorPolicy.conservation("DATE","",""));denied(()->SectorPolicy.conservation("PHYSICAL","2027-01-01","2027-01-02"));denied(()->SectorPolicy.conservation("NA","2027-01-01",""));denied(()->SectorPolicy.conservation("PHYSICAL","",""));
  eq(1500L,SectorPolicy.scaled(1000,3000,2000));denied(()->SectorPolicy.scaled(1,1,3));denied(()->SectorPolicy.scaled(1000,0,1000));
  SectorPolicy.orderTransition("BAR","ORDERED","SERVED");count++;SectorPolicy.orderTransition("KITCHEN","ORDERED","PREPARING");count++;SectorPolicy.orderTransition("KITCHEN","PREPARING","READY");count++;SectorPolicy.orderTransition("KITCHEN","READY","SERVED");count++;
  denied(()->SectorPolicy.orderTransition("KITCHEN","ORDERED","SERVED"));denied(()->SectorPolicy.orderTransition("BAR","SERVED","CANCELLED"));denied(()->SectorPolicy.orderTransition("BAR","PAID","SERVED"));
  eq(2L,SectorPolicy.packAvailable(List.of(5000L,2000L),List.of(1000L,1000L)));eq(0L,SectorPolicy.packAvailable(List.of(0L),List.of(1000L)));denied(()->SectorPolicy.packAvailable(List.of(1L),List.of(0L)));
  eq(-100L,SectorPolicy.variance(1000,900));eq("2027-01-01",SectorPolicy.warrantyEnd("2026-01-01",365));denied(()->SectorPolicy.warrantyEnd("2026-01-01",-1));
  System.out.println("TOTAL "+count);
 }
}
