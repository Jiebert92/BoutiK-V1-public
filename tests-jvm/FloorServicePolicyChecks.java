import cm.multicommerce.client.FloorServicePolicy;
import java.util.*;
public class FloorServicePolicyChecks {
 static int checks;
 static void ok(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
 static void rejects(Runnable r,String code){checks++;try{r.run();throw new AssertionError("Expected "+code);}catch(IllegalArgumentException e){if(!code.equals(e.getMessage()))throw e;}}
 public static void main(String[] args){
  for(int n=0;n<=24;n++){
   ok(FloorServicePolicy.capacity(n,null)==n);ok(FloorServicePolicy.capacity(4,n)==n);
   FloorServicePolicy.resize(24,n,Collections.emptyList());checks++;
   if(n>0){FloorServicePolicy.resize(n,n,Arrays.asList(1,n));checks++;}
  }
  rejects(()->FloorServicePolicy.capacity(-1,null),"FLOOR_CAPACITY_INVALID");
  rejects(()->FloorServicePolicy.capacity(4,25),"FLOOR_CAPACITY_INVALID");
  rejects(()->FloorServicePolicy.resize(8,4,Arrays.asList(1,5)),"FLOOR_TEMP_SEAT_IN_USE");
  FloorServicePolicy.resize(8,4,Arrays.asList(1,4));checks++;
  FloorServicePolicy.tables(Arrays.asList("a","b"));checks++;
  rejects(()->FloorServicePolicy.tables(Arrays.asList("a","a")),"FLOOR_TABLE_GROUP_INVALID");
  rejects(()->FloorServicePolicy.tables(Arrays.asList("a")),"FLOOR_TABLE_GROUP_INVALID");
  rejects(()->FloorServicePolicy.tables(Arrays.asList("a","")),"FLOOR_TABLE_GROUP_INVALID");
  rejects(()->FloorServicePolicy.tables(Arrays.asList("a",null)),"FLOOR_TABLE_GROUP_INVALID");
  List<String> max=new ArrayList<>();for(int i=0;i<12;i++)max.add("t"+i);FloorServicePolicy.tables(max);checks++;
  max.add("t12");rejects(()->FloorServicePolicy.tables(max),"FLOOR_TABLE_GROUP_INVALID");
  for(int n=1;n<=24;n++){ok(FloorServicePolicy.seatNumber("A","A"+n)==n);ok(FloorServicePolicy.seatNumber("Table 10 · ","Table 10 · "+n)==n);}
  for(String bad:Arrays.asList("A0","A-1","A01","B1","A1x","A","A2147483648"))ok(FloorServicePolicy.seatNumber("A",bad)==-1);
  FloorServicePolicy.exactOrders(Arrays.asList("o1","o2"),Arrays.asList("o2","o1"));checks++;
  rejects(()->FloorServicePolicy.exactOrders(Arrays.asList("o1"),Arrays.asList("o1","o2")),"FLOOR_GROUP_BILL_CHANGED");
  rejects(()->FloorServicePolicy.exactOrders(Arrays.asList("o1","o2"),Arrays.asList("o1")),"FLOOR_GROUP_BILL_CHANGED");
  rejects(()->FloorServicePolicy.exactOrders(Arrays.asList("o1","o1"),Arrays.asList("o1")),"SECTOR_LINES");
  rejects(()->FloorServicePolicy.exactOrders(Collections.emptyList(),Collections.emptyList()),"SECTOR_LINES");
  System.out.println("PASS "+checks+" production service assertions");
 }
}
