import cm.multicommerce.client.CommercialPolicy;import java.util.*;
public final class CommercialPolicyChecks {
 static int passed;static void yes(boolean v){if(!v)throw new AssertionError();}static void test(String n,Runnable r){r.run();passed++;System.out.println("PASS "+n);}static void denied(String c,Runnable r){try{r.run();throw new AssertionError(c);}catch(IllegalArgumentException e){yes(c.equals(e.getMessage()));}}
 public static void main(String[] args){
  test("amount_positive",()->yes(CommercialPolicy.amount(1,true)==1));
  test("zero_allowed",()->yes(CommercialPolicy.amount(0,false)==0));
  test("negative_denied",()->denied("COMMERCIAL_AMOUNT_INVALID",()->CommercialPolicy.amount(-1,false)));
  test("bound_denied",()->denied("COMMERCIAL_AMOUNT_INVALID",()->CommercialPolicy.amount(Long.MAX_VALUE,false)));
  test("zero_positive_denied",()->denied("COMMERCIAL_AMOUNT_INVALID",()->CommercialPolicy.amount(0,true)));
  test("partial_return",()->yes(CommercialPolicy.returnedAmount(1000,10000,0,3000)==300));
  test("rounding_first",()->yes(CommercialPolicy.returnedAmount(10,3,0,1)==3));
  test("rounding_second",()->yes(CommercialPolicy.returnedAmount(10,3,1,1)==3));
  test("rounding_last",()->yes(CommercialPolicy.returnedAmount(10,3,2,1)==4));
  test("overreturn_denied",()->denied("COMMERCIAL_RETURN_EXCEEDED",()->CommercialPolicy.returnedAmount(100,1000,500,501)));
  test("zero_value_physical_return",()->yes(CommercialPolicy.returnedAmount(0,1000,0,1000)==0));
  test("due_cash",()->yes(CommercialPolicy.due(1000,0,300)==700));
  test("due_after_credit",()->yes(CommercialPolicy.due(1000,200,300)==500));
  test("paid_invoice_due_zero",()->yes(CommercialPolicy.due(1000,200,1000)==0));
  test("excess_credit_denied",()->denied("COMMERCIAL_CREDIT_EXCEEDED",()->CommercialPolicy.due(1000,1001,0)));
  test("unpaid_credit_no_cash_refund",()->yes(CommercialPolicy.refundable(1000,200,0,0)==0));
  test("partial_paid_refund",()->yes(CommercialPolicy.refundable(1000,800,500,0)==300));
  test("refund_reduced_by_previous",()->yes(CommercialPolicy.refundable(1000,800,500,200)==100));
  test("no_double_refund",()->yes(CommercialPolicy.refundable(1000,800,500,300)==0));
  test("group_exact_total",()->yes(CommercialPolicy.negotiate(Map.of("a",100L,"b",200L),250).values().stream().mapToLong(Long::longValue).sum()==250));
  test("group_stable_tie",()->yes(CommercialPolicy.negotiate(Map.of("b",1L,"a",1L),1).equals(Map.of("a",1L,"b",0L))));
  test("empty_group_denied",()->denied("COMMERCIAL_LINES_INVALID",()->CommercialPolicy.negotiate(Map.of(),100)));
  test("zero_group_basis_denied",()->denied("COST_BASE_ZERO",()->CommercialPolicy.negotiate(Map.of("a",0L),100)));
  test("negotiated_zero_total_denied",()->denied("COMMERCIAL_AMOUNT_INVALID",()->CommercialPolicy.negotiate(Map.of("a",100L),0)));
  test("immutable_group_result",()->{try{CommercialPolicy.negotiate(Map.of("a",100L),100).clear();throw new AssertionError();}catch(UnsupportedOperationException expected){}});
  test("all_return_splits_reconcile_2000_cases",()->{Random r=new Random(61);for(int i=0;i<2000;i++){long qty=1+r.nextInt(1000),amount=r.nextInt(100000),returned=0,sum=0;while(returned<qty){long part=1+r.nextInt((int)(qty-returned));sum+=CommercialPolicy.returnedAmount(amount,qty,returned,part);returned+=part;}yes(sum==amount);}});
  test("refund_debt_conservation_2000_cases",()->{Random r=new Random(62);for(int i=0;i<2000;i++){long total=1+r.nextInt(100000),paid=r.nextInt((int)total+1),credits=r.nextInt((int)total+1);long due=CommercialPolicy.due(total,credits,paid),refund=CommercialPolicy.refundable(total,credits,paid,0);yes(total-credits-paid==due-refund);}});
  System.out.println("TOTAL "+passed);
 }
}
