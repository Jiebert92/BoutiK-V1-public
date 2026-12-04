package cm.multicommerce.client;
import java.util.*;
/** Pure domain rules shared by production commands and JVM checks. */
public final class FloorServicePolicy {
 private FloorServicePolicy(){}
 private static void rule(boolean ok,String code){if(!ok)throw new IllegalArgumentException(code);}
 public static int capacity(int base,Integer override){int n=override==null?base:override;rule(n>=0&&n<=24,"FLOOR_CAPACITY_INVALID");return n;}
 public static void resize(int current,int next,Collection<Integer> protectedSeats){
  capacity(current,null);capacity(next,null);
  for(int seat:protectedSeats)rule(seat<=next,"FLOOR_TEMP_SEAT_IN_USE");
 }
 public static void tables(List<String> ids){rule(ids.size()>=2&&ids.size()<=12&&new HashSet<>(ids).size()==ids.size(),"FLOOR_TABLE_GROUP_INVALID");for(String id:ids)rule(id!=null&&!id.trim().isEmpty(),"FLOOR_TABLE_GROUP_INVALID");}
 public static int seatNumber(String label,String seat){
  if(label==null||seat==null||!seat.startsWith(label))return -1;
  try{String n=seat.substring(label.length());int value=Integer.parseInt(n);return value>0&&n.equals(Integer.toString(value))?value:-1;}catch(RuntimeException e){return -1;}
 }
 public static void exactOrders(Collection<String> expected,Collection<String> actual){
  rule(!expected.isEmpty()&&expected.size()<=100&&new HashSet<>(expected).size()==expected.size(),"SECTOR_LINES");
  rule(expected.size()==actual.size()&&new HashSet<>(expected).equals(new HashSet<>(actual)),"FLOOR_GROUP_BILL_CHANGED");
 }
}
