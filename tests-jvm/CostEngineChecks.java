import cm.multicommerce.client.CostEngine;
import cm.multicommerce.client.CostEngine.*;
import java.math.*;
import java.time.*;
import java.util.*;

public final class CostEngineChecks {
    static int passed;
    static void yes(boolean value) {if(!value)throw new AssertionError();}
    static void equal(Object expected,Object actual) {if(!Objects.equals(expected,actual))throw new AssertionError(expected+" != "+actual);}
    static void check(String id,Runnable work) {work.run();passed++;System.out.println("PASS "+id);}
    static void denied(String code,Runnable work) {
        try {work.run();throw new AssertionError("Expected "+code);}
        catch(IllegalArgumentException error) {equal(code,error.getMessage());}
    }
    static Exact q(long n,long d) {return new Exact(n,d);}
    static AllocationTarget t(String id,long n) {return new AllocationTarget(id,"value",q(n,1));}
    static Horizon h(String store) {return new Horizon(store,LocalDate.of(2025,1,1),LocalDate.of(2025,12,31));}
    static Reference reference() {return new Reference("k1","ROLLING_ACTUAL",h("s"),h("s"),2000,10000,LocalDate.of(2026,1,1));}
    static Quote quote(long cd1,MarginKind kind,Exact margin,long owner) {return CostEngine.quote("s",LocalDate.of(2026,1,1),q(cd1,1),reference(),kind,margin,1,RoundingMode.HALF_UP,owner);}
    static Layer layer(String id,String date,long qty,long unit) {return new Layer(id,"s","p",LocalDate.parse(date),qty,q(unit,1));}
    public static void main(String[] args) {
        check("ratio_reduced",()->equal(q(1,3),q(2,6)));
        check("ratio_negative_denominator",()->equal(q(-1,3),q(1,-3)));
        check("ratio_zero_denominator_denied",()->denied("COST_RATIO_INVALID",()->q(1,0)));
        check("rational_exact_sum",()->equal(Exact.ONE,q(1,3).add(q(2,3))));
        check("division_zero_denied",()->denied("COST_BASE_ZERO",()->Exact.ONE.divide(Exact.ZERO)));
        check("allocation_by_purchase_value",()->equal(Map.of("a",100L,"b",200L),CostEngine.allocate(300,AllocationBasis.PURCHASE_VALUE,List.of(t("a",100),t("b",200))).shares));
        check("allocation_tie_stable_id",()->equal(Map.of("a",1L,"b",0L,"c",0L),CostEngine.allocate(1,AllocationBasis.CUSTOM,List.of(t("c",1),t("b",1),t("a",1))).shares));
        check("allocation_order_independent",()->equal(CostEngine.allocate(101,AllocationBasis.WEIGHT,List.of(t("a",1),t("b",2))).shares,CostEngine.allocate(101,AllocationBasis.WEIGHT,List.of(t("b",2),t("a",1))).shares));
        check("allocation_exact_share_preserved",()->equal(q(1,3),CostEngine.allocate(1,AllocationBasis.CUSTOM,List.of(t("a",1),t("b",2))).exactShares.get("a")));
        check("zero_weight_not_assigned_remainder",()->equal(0L,CostEngine.allocate(1,AllocationBasis.CUSTOM,List.of(t("a",0),t("b",1))).shares.get("a")));
        check("zero_total_denied",()->denied("COST_BASE_ZERO",()->CostEngine.allocate(10,AllocationBasis.CUSTOM,List.of(t("a",0)))));
        check("duplicate_target_denied",()->denied("COST_TARGET_DUPLICATE",()->CostEngine.allocate(10,AllocationBasis.CUSTOM,List.of(t("a",1),t("a",2)))));
        check("mixed_weight_dimensions_denied",()->denied("COST_WEIGHT_DIMENSION_MISMATCH",()->CostEngine.allocate(10,AllocationBasis.WEIGHT,List.of(new AllocationTarget("a","kg",q(1,1)),new AllocationTarget("b","litre",q(1,1))))));
        check("direct_multiple_targets_denied",()->denied("COST_DIRECT_TARGET_INVALID",()->CostEngine.allocate(10,AllocationBasis.DIRECT,List.of(t("a",1),t("b",1)))));
        check("negative_charge_denied",()->denied("COST_AMOUNT_INVALID",()->CostEngine.allocate(-1,AllocationBasis.DIRECT,List.of(t("a",1)))));
        check("zero_charge_explicitly_zero",()->equal(0L,CostEngine.allocate(0,AllocationBasis.DIRECT,List.of(t("a",1))).shares.get("a")));
        check("immutable_allocation",()->{try {CostEngine.allocate(1,AllocationBasis.DIRECT,List.of(t("a",1))).shares.clear();throw new AssertionError();}catch(UnsupportedOperationException expected){}});
        check("reconciliation_random_2000_cases",()->{
            Random random=new Random(4163);
            for(int test=0;test<2000;test++) {
                int count=1+random.nextInt(20);List<AllocationTarget> targets=new ArrayList<>();
                for(int i=0;i<count;i++)targets.add(t("id-"+i,1+random.nextInt(100000)));
                long amount=random.nextInt(1000000000);Allocation result=CostEngine.allocate(amount,AllocationBasis.CUSTOM,targets);
                equal(amount,result.shares.values().stream().mapToLong(Long::longValue).sum());
                Exact sum=Exact.ZERO;for(Exact share:result.exactShares.values())sum=sum.add(share);equal(q(amount,1),sum);
                for(String id:result.shares.keySet()) {
                    Exact delta=q(result.shares.get(id),1).subtract(result.exactShares.get(id));
                    yes(delta.compareTo(q(-1,1))>0 && delta.compareTo(Exact.ONE)<0);
                }
            }
        });
        check("landed_total_and_unit",()->{Landed l=CostEngine.landed(10000L,5000,1000);equal(15000L,l.totalAmount);equal(q(15000,1),l.unitCost);});
        check("landed_fractional_unit",()->equal(q(1000,3),CostEngine.landed(1000L,0,3000).unitCost));
        check("unknown_purchase_not_zero",()->denied("COST_PURCHASE_UNKNOWN",()->CostEngine.landed(null,0,1000)));
        check("zero_retained_quantity_denied",()->denied("COST_QUANTITY_INVALID",()->CostEngine.landed(1000L,0,0)));
        check("landed_bound_checked",()->denied("COST_AMOUNT_INVALID",()->CostEngine.landed(1000000000000L,1,1000)));
        check("k_reference_exact",()->equal(q(1,5),reference().k));
        check("scope_mismatch_denied",()->denied("COST_REFERENCE_SCOPE_MISMATCH",()->new Reference("k","ROLLING_ACTUAL",h("s"),h("other"),1,10,LocalDate.of(2026,1,1))));
        check("horizon_mismatch_denied",()->denied("COST_REFERENCE_SCOPE_MISMATCH",()->new Reference("k","ROLLING_ACTUAL",h("s"),new Horizon("s",LocalDate.of(2025,2,1),LocalDate.of(2025,12,31)),1,10,LocalDate.of(2026,1,1))));
        check("k_zero_base_denied",()->denied("COST_BASE_ZERO",()->new Reference("k","ROLLING_ACTUAL",h("s"),h("s"),1,0,LocalDate.of(2026,1,1))));
        check("short_horizon_flag",()->{Horizon h=new Horizon("s",LocalDate.of(2025,12,1),LocalDate.of(2025,12,31));yes(new Reference("k","ROLLING_ACTUAL",h,h,1,10,LocalDate.of(2026,1,1)).shortHorizon);});
        check("annual_horizon_not_short",()->yes(!reference().shortHorizon));
        check("startup_budget_effective_inside_budget_year",()->{Horizon h=h("s");Reference r=new Reference("budget","BUDGET_ANNUAL",h,h,20,100,h.from);equal(q(1,5),r.k);});
        check("rolling_cannot_use_unfinished_period",()->denied("COST_REFERENCE_EFFECTIVE_INVALID",()->new Reference("k","ROLLING_ACTUAL",h("s"),h("s"),1,10,LocalDate.of(2025,6,1))));
        check("unknown_method_denied",()->denied("COST_REFERENCE_METHOD_INVALID",()->new Reference("k","anything",h("s"),h("s"),1,10,LocalDate.of(2026,1,1))));
        check("normative_cd1_k_cc2_markup",()->{Quote x=quote(15000,MarginKind.MARKUP_PERCENT,q(30,1),25000);equal(q(3000,1),x.operatingShare);equal(q(18000,1),x.cc2Estimated);equal(q(23400,1),x.suggestedSource);equal(23400L,x.suggestedRounded);equal(25000L,x.ownerPrice);});
        check("markup_not_margin_on_revenue",()->equal(q(23400,1),quote(15000,MarginKind.MARKUP_PERCENT,q(30,1),25000).suggestedSource));
        check("fixed_margin",()->equal(q(20000,1),quote(15000,MarginKind.FIXED,q(2000,1),25000).suggestedSource));
        check("negative_contribution_visible",()->equal(q(-8000,1),quote(15000,MarginKind.FIXED,q(0,1),10000).estimatedContribution));
        check("gross_margin_distinct_from_estimated_contribution",()->{Quote x=quote(15000,MarginKind.FIXED,q(0,1),25000);equal(q(10000,1),x.commercialMargin);equal(q(7000,1),x.estimatedContribution);});
        check("commercial_rounding_does_not_change_source",()->{Quote x=CostEngine.quote("s",LocalDate.of(2026,1,1),q(101,1),reference(),MarginKind.FIXED,Exact.ZERO,50,RoundingMode.CEILING,150);equal(q(606,5),x.suggestedSource);equal(150L,x.suggestedRounded);});
        check("wrong_store_quote_denied",()->denied("COST_REFERENCE_STORE_MISMATCH",()->CostEngine.quote("other",LocalDate.of(2026,1,1),q(100,1),reference(),MarginKind.FIXED,Exact.ZERO,1,RoundingMode.HALF_UP,100)));
        check("not_effective_quote_denied",()->denied("COST_REFERENCE_NOT_EFFECTIVE",()->CostEngine.quote("s",LocalDate.of(2025,12,31),q(100,1),reference(),MarginKind.FIXED,Exact.ZERO,1,RoundingMode.HALF_UP,100)));
        check("observed_k_does_not_mutate_reference",()->{Reference r=reference();Horizon h=new Horizon("s",LocalDate.of(2026,1,1),LocalDate.of(2026,1,31));equal(q(1,10),CostEngine.observedDelta(r,h,h,300,1000));equal(q(1,5),r.k);});
        check("threshold_percentage_points",()->{yes(CostEngine.exceedsThreshold(q(1,10),q(5,1)));yes(!CostEngine.exceedsThreshold(q(1,20),q(5,1)));yes(CostEngine.exceedsThreshold(q(-1,10),q(5,1)));});
        List<Layer> layers=List.of(layer("b","2026-01-02",1000,200),layer("a","2026-01-01",1000,100));
        check("weighted_average",()->{Valuation v=CostEngine.value("s","p",1000,layers,ValuationMethod.WEIGHTED_AVERAGE,null);equal(q(150,1),v.total);equal(q(150,1),v.unitCost);yes(v.consumedMilli.isEmpty());});
        check("fifo_oldest_first",()->{Valuation v=CostEngine.value("s","p",1500,layers,ValuationMethod.FIFO,null);equal(q(200,1),v.total);equal(Map.of("a",1000L,"b",500L),v.consumedMilli);});
        check("specific_identification",()->equal(q(200,1),CostEngine.value("s","p",1000,layers,ValuationMethod.SPECIFIC,"b").total));
        check("specific_cannot_borrow_other_layer",()->denied("COST_SPECIFIC_UNAVAILABLE",()->CostEngine.value("s","p",1500,layers,ValuationMethod.SPECIFIC,"b")));
        check("insufficient_stock_denied",()->denied("COST_INSUFFICIENT_STOCK",()->CostEngine.value("s","p",2001,layers,ValuationMethod.FIFO,null)));
        check("layer_store_scope_denied",()->denied("COST_LAYER_SCOPE_MISMATCH",()->CostEngine.value("other","p",1000,layers,ValuationMethod.FIFO,null)));
        check("layer_product_scope_denied",()->denied("COST_LAYER_SCOPE_MISMATCH",()->CostEngine.value("s","other",1000,layers,ValuationMethod.FIFO,null)));
        check("layer_duplicate_denied",()->denied("COST_LAYER_DUPLICATE",()->CostEngine.value("s","p",1000,List.of(layers.get(0),layers.get(0)),ValuationMethod.FIFO,null)));
        check("simulation_does_not_consume_layers",()->{CostEngine.value("s","p",1000,layers,ValuationMethod.FIFO,null);equal(1000L,layers.get(1).remainingMilli);});
        check("fractional_fifo_exact",()->equal(q(1,3),CostEngine.value("s","p",1,List.of(new Layer("x","s","p",LocalDate.of(2026,1,1),3,q(1000,3))),ValuationMethod.FIFO,null).total));
        System.out.println("TOTAL "+passed);
    }
}
