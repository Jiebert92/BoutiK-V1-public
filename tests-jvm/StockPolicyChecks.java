import cm.multicommerce.client.StockPolicy;
import cm.multicommerce.client.StockPolicy.Layer;
import java.time.*;import java.util.*;
public final class StockPolicyChecks {
 static int passed;static LocalDate today=LocalDate.of(2026,11,21);
 static void yes(boolean value){if(!value)throw new AssertionError();}
 static void test(String name,Runnable work){work.run();passed++;System.out.println("PASS "+name);}
 static void denied(String code,Runnable work){try{work.run();throw new AssertionError(code);}catch(IllegalArgumentException e){yes(code.equals(e.getMessage()));}}
 static Layer l(String id,String expiry,long qty){return new Layer(id,expiry,"2026-01-01",qty);}
 public static void main(String[] args){
  test("quantity_positive",()->yes(StockPolicy.quantity(1,true)==1));
  test("quantity_zero_allowed",()->yes(StockPolicy.quantity(0,false)==0));
  test("quantity_zero_positive_denied",()->denied("STOCK_QUANTITY_INVALID",()->StockPolicy.quantity(0,true)));
  test("quantity_negative_denied",()->denied("STOCK_QUANTITY_INVALID",()->StockPolicy.quantity(-1,false)));
  test("quantity_overflow_bound",()->denied("STOCK_QUANTITY_INVALID",()->StockPolicy.quantity(Long.MAX_VALUE,false)));
  test("remaining_partial",()->yes(StockPolicy.remaining(1000,300,200)==500));
  test("remaining_fully_received",()->yes(StockPolicy.remaining(1000,1000,0)==0));
  test("remaining_incident_is_not_receipt",()->yes(StockPolicy.remaining(1000,0,1000)==0));
  test("overreceipt_denied",()->denied("STOCK_TRANSFER_OVER_RECEIPT",()->StockPolicy.remaining(1000,1001,0)));
  test("incident_plus_receipt_bound",()->denied("STOCK_TRANSFER_OVER_RECEIPT",()->StockPolicy.remaining(1000,600,401)));
  test("no_date_not_expired",()->yes(!StockPolicy.expired(null,today)));
  test("expiry_today_not_past",()->yes(!StockPolicy.expired("2026-11-21",today)));
  test("expiry_yesterday_past",()->yes(StockPolicy.expired("2026-11-20",today)));
  test("request_accept",()->StockPolicy.transition("REQUESTED","ACCEPTED"));
  test("request_reject",()->StockPolicy.transition("REQUESTED","REJECTED"));
  test("accepted_dispatch",()->StockPolicy.transition("ACCEPTED","DISPATCHED"));
  test("accepted_cancel",()->StockPolicy.transition("ACCEPTED","CANCELLED"));
  test("partial_partial",()->StockPolicy.transition("PARTIAL","PARTIAL"));
  test("partial_received",()->StockPolicy.transition("PARTIAL","RECEIVED"));
  test("cannot_dispatch_unaccepted",()->denied("STOCK_TRANSFER_TRANSITION_INVALID",()->StockPolicy.transition("REQUESTED","DISPATCHED")));
  test("cannot_cancel_after_dispatch",()->denied("STOCK_TRANSFER_TRANSITION_INVALID",()->StockPolicy.transition("DISPATCHED","CANCELLED")));
  test("cannot_reopen_received",()->denied("STOCK_TRANSFER_TRANSITION_INVALID",()->StockPolicy.transition("RECEIVED","PARTIAL")));
  test("fefo_expiry_before_receipt",()->{Map<String,Long> r=StockPolicy.fefo(List.of(l("later","2027-01-01",1000),l("soon","2026-11-22",1000)),1500,today);yes(new ArrayList<>(r.keySet()).equals(List.of("soon","later")));yes(r.get("soon")==1000&&r.get("later")==500);});
  test("fefo_excludes_expired",()->yes(StockPolicy.fefo(List.of(l("old","2026-11-20",1000),l("new","2026-11-22",1000)),1000,today).equals(Map.of("new",1000L))));
  test("fefo_no_date_last",()->yes(new ArrayList<>(StockPolicy.fefo(List.of(l("fresh",null,1000),l("dated","2026-12-01",1000)),1500,today).keySet()).equals(List.of("dated","fresh"))));
  test("fefo_stable_tie",()->yes(new ArrayList<>(StockPolicy.fefo(List.of(l("b",null,1000),l("a",null,1000)),1500,today).keySet()).equals(List.of("a","b"))));
  test("fefo_insufficient_denied",()->denied("INSUFFICIENT_SOURCE_STOCK",()->StockPolicy.fefo(List.of(l("a",null,1000)),1001,today)));
  test("fefo_duplicate_denied",()->denied("STOCK_LAYER_DUPLICATE",()->StockPolicy.fefo(List.of(l("a",null,1000),l("a",null,1000)),1000,today)));
  test("fefo_immutable",()->{try{StockPolicy.fefo(List.of(l("a",null,1000)),1000,today).clear();throw new AssertionError();}catch(UnsupportedOperationException expected){}});
  test("conservation_2000_sequences",()->{Random random=new Random(51);for(int i=0;i<2000;i++){long sent=1+random.nextInt(100000);long received=random.nextInt((int)sent+1);long incident=random.nextInt((int)(sent-received)+1);yes(sent==received+incident+StockPolicy.remaining(sent,received,incident));}});
  System.out.println("TOTAL "+passed);
 }
}
