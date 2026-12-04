import cm.multicommerce.client.FloorMovePolicy;
import java.util.*;
public class FloorMovePolicyChecks {
 static int checks;
 static void ok(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
 static void rejects(Runnable r,String code){checks++;try{r.run();throw new AssertionError("Expected "+code);}catch(IllegalArgumentException e){if(!code.equals(e.getMessage()))throw e;}}
 public static void main(String[] args){
  List<String> all=Arrays.asList("o1","o2","o3"),none=Collections.emptyList();
  ok(FloorMovePolicy.select("PERSON_ONLY",all,none,true).isEmpty());
  ok(FloorMovePolicy.select("PERSON_ALL",all,Arrays.asList("o3","o1","o2"),true).equals(all));
  ok(FloorMovePolicy.select("LINES_ONLY",all,Arrays.asList("o2"),true).equals(Arrays.asList("o2")));
  ok(FloorMovePolicy.select("LINES_ONLY",all,Arrays.asList("o2"),false).size()==1);
  ok(FloorMovePolicy.select("PERSON_ALL",none,none,true).isEmpty());
  rejects(()->FloorMovePolicy.select("PERSON_ONLY",all,Arrays.asList("o1"),true),"FLOOR_MOVE_SELECTION");
  rejects(()->FloorMovePolicy.select("PERSON_ALL",all,Arrays.asList("o1"),true),"FLOOR_MOVE_SELECTION");
  rejects(()->FloorMovePolicy.select("LINES_ONLY",all,none,true),"FLOOR_MOVE_SELECTION");
  rejects(()->FloorMovePolicy.select("LINES_ONLY",all,Arrays.asList("foreign"),true),"SECTOR_ORDER_CHANGED");
  rejects(()->FloorMovePolicy.select("LINES_ONLY",all,Arrays.asList("o1","o1"),true),"SECTOR_LINES");
  rejects(()->FloorMovePolicy.select("PERSON_ONLY",all,none,false),"FLOOR_MOVE_NO_PERSON");
  rejects(()->FloorMovePolicy.select("PERSON_ALL",all,all,false),"FLOOR_MOVE_NO_PERSON");
  rejects(()->FloorMovePolicy.mode("UNKNOWN"),"FLOOR_MOVE_MODE");rejects(()->FloorMovePolicy.mode(null),"FLOOR_MOVE_MODE");
  ok(FloorMovePolicy.person("PERSON_ONLY"));ok(FloorMovePolicy.person("PERSON_ALL"));ok(!FloorMovePolicy.person("LINES_ONLY"));
  FloorMovePolicy.destination(true,false,false,false);checks++;
  rejects(()->FloorMovePolicy.destination(true,true,false,true),"SECTOR_SEAT_OCCUPIED");
  rejects(()->FloorMovePolicy.destination(true,false,true,true),"SECTOR_SEAT_OCCUPIED");
  rejects(()->FloorMovePolicy.destination(false,true,false,false),"FLOOR_MOVE_MERGE_CONFIRM");
  rejects(()->FloorMovePolicy.destination(false,false,true,false),"FLOOR_MOVE_MERGE_CONFIRM");
  FloorMovePolicy.destination(false,true,true,true);checks++;
  FloorMovePolicy.group(null,null);checks++;FloorMovePolicy.group("g","g");checks++;
  rejects(()->FloorMovePolicy.group("g",null),"FLOOR_MOVE_GROUP_BOUNDARY");
  rejects(()->FloorMovePolicy.group(null,"g"),"FLOOR_MOVE_GROUP_BOUNDARY");
  rejects(()->FloorMovePolicy.group("g","other"),"FLOOR_MOVE_GROUP_BOUNDARY");
  Map<String,Long> snapshot=new HashMap<>();snapshot.put("o1",0L);snapshot.put("o2",3L);
  FloorMovePolicy.snapshot(snapshot,new HashMap<>(snapshot));checks++;
  Map<String,Long> changed=new HashMap<>(snapshot);changed.put("o2",4L);
  rejects(()->FloorMovePolicy.snapshot(snapshot,changed),"FLOOR_MOVE_CHANGED");
  rejects(()->FloorMovePolicy.snapshot(snapshot,Collections.emptyMap()),"FLOOR_MOVE_CHANGED");
  ok(FloorMovePolicy.state(true,none).equals("SEATED"));ok(FloorMovePolicy.state(false,none).equals("DONE"));
  ok(FloorMovePolicy.state(false,Arrays.asList("SERVED")).equals("SERVED"));
  ok(FloorMovePolicy.state(true,Arrays.asList("ORDERED","SERVED")).equals("ORDERED"));
  rejects(()->FloorMovePolicy.state(false,Arrays.asList("PAID")),"SECTOR_ORDER_CHANGED");
  // Every subset up to eight lines: selected-line transfer never changes the input set.
  for(int n=1;n<=8;n++){
   List<String> active=new ArrayList<>();for(int i=0;i<n;i++)active.add("o"+i);
   for(int mask=1;mask<(1<<n);mask++){
    List<String> chosen=new ArrayList<>();for(int i=0;i<n;i++)if((mask&(1<<i))!=0)chosen.add(active.get(i));
    List<String> result=FloorMovePolicy.select("LINES_ONLY",active,chosen,true);
    ok(result.equals(chosen));ok(active.size()==n);ok(new HashSet<>(result).size()==Integer.bitCount(mask));
   }
  }
  List<String> tooMany=new ArrayList<>();for(int i=0;i<101;i++)tooMany.add("o"+i);
  rejects(()->FloorMovePolicy.select("PERSON_ALL",tooMany,tooMany,true),"SECTOR_LINES");
  System.out.println("PASS "+checks+" production move assertions");
 }
}
