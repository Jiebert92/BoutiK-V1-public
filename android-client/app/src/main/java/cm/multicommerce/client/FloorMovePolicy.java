package cm.multicommerce.client;
import java.util.*;
/** Pure move semantics; the repository owns authorization, transaction and persistence. */
public final class FloorMovePolicy {
 private FloorMovePolicy(){}
 public enum Mode { PERSON_ONLY, PERSON_ALL, LINES_ONLY }
 private static void rule(boolean ok,String code){if(!ok)throw new IllegalArgumentException(code);}
 public static Mode mode(String text){try{return Mode.valueOf(text);}catch(RuntimeException e){throw new IllegalArgumentException("FLOOR_MOVE_MODE");}}
 public static boolean person(String mode){return mode(mode)!=Mode.LINES_ONLY;}
 public static List<String> select(String mode,List<String> active,List<String> chosen,boolean sourcePerson){
  Mode m=mode(mode);rule(active.size()<=100&&new HashSet<>(active).size()==active.size(),"SECTOR_LINES");
  rule(chosen.size()<=100&&new HashSet<>(chosen).size()==chosen.size(),"SECTOR_LINES");
  rule(new HashSet<>(active).containsAll(chosen),"SECTOR_ORDER_CHANGED");
  if(m!=Mode.LINES_ONLY)rule(sourcePerson,"FLOOR_MOVE_NO_PERSON");
  if(m==Mode.PERSON_ONLY){rule(chosen.isEmpty(),"FLOOR_MOVE_SELECTION");return Collections.emptyList();}
  if(m==Mode.PERSON_ALL){rule(chosen.size()==active.size()&&new HashSet<>(chosen).equals(new HashSet<>(active)),"FLOOR_MOVE_SELECTION");return new ArrayList<>(active);}
  rule(!chosen.isEmpty(),"FLOOR_MOVE_SELECTION");return new ArrayList<>(chosen);
 }
 public static void destination(boolean movePerson,boolean occupied,boolean hasOrders,boolean mergeConfirmed){
  if(movePerson)rule(!occupied&&!hasOrders,"SECTOR_SEAT_OCCUPIED");
  else if(occupied||hasOrders)rule(mergeConfirmed,"FLOOR_MOVE_MERGE_CONFIRM");
 }
 public static void group(String source,String target){rule(Objects.equals(source,target),"FLOOR_MOVE_GROUP_BOUNDARY");}
 public static void snapshot(Map<String,Long> expected,Map<String,Long> actual){rule(expected.equals(actual),"FLOOR_MOVE_CHANGED");}
 public static String state(boolean person,List<String> activeStatuses){
  if(activeStatuses.isEmpty())return person?"SEATED":"DONE";
  for(String status:activeStatuses)rule(Arrays.asList("ORDERED","PREPARING","READY","SERVED").contains(status),"SECTOR_ORDER_CHANGED");
  return activeStatuses.stream().allMatch("SERVED"::equals)?"SERVED":"ORDERED";
 }
}
