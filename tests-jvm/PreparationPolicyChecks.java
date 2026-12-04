import cm.multicommerce.client.PreparationPolicy;
public class PreparationPolicyChecks {
 static int checks;
 static void ok(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
 static void reject(Runnable r,String code){checks++;try{r.run();throw new AssertionError("Expected "+code);}catch(IllegalArgumentException e){if(!code.equals(e.getMessage()))throw e;}}
 public static void main(String[] args){
  ok(PreparationPolicy.label("  Grill  ").equals("Grill"));reject(()->PreparationPolicy.label(" "),"INVALID_TEXT");reject(()->PreparationPolicy.label(null),"INVALID_TEXT");reject(()->PreparationPolicy.label("x".repeat(81)),"INVALID_TEXT");
  for(int prep=0;prep<2;prep++)for(int station=0;station<2;station++)for(int active=0;active<2;active++){
   final boolean p=prep==1,s=station==1,a=active==1;
   if(a&&p==s)ok(PreparationPolicy.route(p,s,a).equals(p?"KITCHEN":"BAR"));else reject(()->PreparationPolicy.route(p,s,a),"PREPARATION_STATION_INVALID");
  }
  for(int i=0;i<30;i++){final long n=i;PreparationPolicy.revision(n,n);checks++;reject(()->PreparationPolicy.revision(n,n+1),"PREPARATION_RULE_CHANGED");}
  ok(PreparationPolicy.next(false,"ORDERED").equals("SERVED"));ok(PreparationPolicy.next(true,"ORDERED").equals("PREPARING"));ok(PreparationPolicy.next(true,"PREPARING").equals("READY"));ok(PreparationPolicy.next(true,"READY").equals("SERVED"));
  reject(()->PreparationPolicy.next(false,"PREPARING"),"SECTOR_ORDER_TRANSITION");reject(()->PreparationPolicy.next(false,"READY"),"SECTOR_ORDER_TRANSITION");
  for(String state:new String[]{"ORDERED","PREPARING","READY","SERVED","PAID","CANCELLED"}){
   ok(!PreparationPolicy.queue(false,state));ok(PreparationPolicy.queue(true,state)==java.util.Arrays.asList("ORDERED","PREPARING","READY").contains(state));
  }
  for(String state:new String[]{"SERVED","PAID","CANCELLED"}){ok(PreparationPolicy.next(true,state)==null);ok(PreparationPolicy.next(false,state)==null);}
  System.out.println("PASS "+checks+" production preparation assertions");
 }
}
