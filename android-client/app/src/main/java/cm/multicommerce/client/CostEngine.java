package cm.multicommerce.client;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/** Exact analytical cost calculations. No payment, stock or catalogue mutation is performed here. */
public final class CostEngine {
    private static final BigInteger MAX=BigInteger.valueOf(1_000_000_000_000L);
    private CostEngine() {}
    private static void rule(boolean ok,String code) {if(!ok)throw new IllegalArgumentException(code);}
    private static String id(String value) {
        rule(value!=null && !value.trim().isEmpty() && value.length()<=200,"COST_ID_INVALID");return value;
    }
    public static long money(long value) {rule(value>=0 && BigInteger.valueOf(value).compareTo(MAX)<=0,"COST_AMOUNT_INVALID");return value;}
    /** Reduced rational; rounding is explicit and occurs only at a presentation/payment boundary. */
    public static final class Exact implements Comparable<Exact> {
        public static final Exact ZERO=new Exact(BigInteger.ZERO,BigInteger.ONE);
        public static final Exact ONE=new Exact(BigInteger.ONE,BigInteger.ONE);
        public final BigInteger numerator,denominator;
        public Exact(long numerator,long denominator) {this(BigInteger.valueOf(numerator),BigInteger.valueOf(denominator));}
        public Exact(BigInteger numerator,BigInteger denominator) {
            rule(numerator!=null && denominator!=null && denominator.signum()!=0,"COST_RATIO_INVALID");
            if(denominator.signum()<0) {numerator=numerator.negate();denominator=denominator.negate();}
            BigInteger gcd=numerator.gcd(denominator);this.numerator=numerator.divide(gcd);this.denominator=denominator.divide(gcd);
        }
        public Exact add(Exact other) {return new Exact(numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)),denominator.multiply(other.denominator));}
        public Exact subtract(Exact other) {return add(new Exact(other.numerator.negate(),other.denominator));}
        public Exact multiply(Exact other) {return new Exact(numerator.multiply(other.numerator),denominator.multiply(other.denominator));}
        public Exact divide(Exact other) {rule(other.numerator.signum()!=0,"COST_BASE_ZERO");return new Exact(numerator.multiply(other.denominator),denominator.multiply(other.numerator));}
        public String decimal(int places) {rule(places>=0 && places<=12,"COST_PRECISION_INVALID");return new BigDecimal(numerator).divide(new BigDecimal(denominator),places,RoundingMode.HALF_UP).toPlainString();}
        public long roundTo(long step,RoundingMode mode) {
            rule(step>0 && step<=1_000_000_000_000L && mode!=null,"COST_ROUNDING_INVALID");
            BigInteger rounded=new BigDecimal(numerator).divide(new BigDecimal(denominator.multiply(BigInteger.valueOf(step))),0,mode).toBigIntegerExact().multiply(BigInteger.valueOf(step));
            rule(rounded.signum()>=0 && rounded.compareTo(MAX)<=0,"COST_AMOUNT_INVALID");return rounded.longValue();
        }
        @Override public int compareTo(Exact other) {return numerator.multiply(other.denominator).compareTo(other.numerator.multiply(denominator));}
        @Override public boolean equals(Object other) {return other instanceof Exact && numerator.equals(((Exact)other).numerator) && denominator.equals(((Exact)other).denominator);}
        @Override public int hashCode() {return Objects.hash(numerator,denominator);}
        @Override public String toString() {return numerator+"/"+denominator;}
    }
    public enum AllocationBasis { DIRECT, PURCHASE_VALUE, WEIGHT, VOLUME, CARTONS, QUANTITY, CUSTOM }
    public static final class AllocationTarget {
        public final String id,dimension;
        public final Exact weight;
        public AllocationTarget(String id,String dimension,Exact weight) {
            this.id=CostEngine.id(id);this.dimension=CostEngine.id(dimension);
            rule(weight!=null && weight.compareTo(Exact.ZERO)>=0,"COST_WEIGHT_INVALID");this.weight=weight;
        }
    }
    public static final class Allocation {
        public final long amount;
        public final AllocationBasis basis;
        public final Map<String,Long> shares;
        public final Map<String,Exact> exactShares;
        private Allocation(long amount,AllocationBasis basis,Map<String,Long> shares,Map<String,Exact> exactShares) {
            this.amount=amount;this.basis=basis;this.shares=Collections.unmodifiableMap(new TreeMap<>(shares));this.exactShares=Collections.unmodifiableMap(new TreeMap<>(exactShares));
        }
    }
    /** Largest remainder, stable identifier tie-break. Allocated francs always reconcile exactly. */
    public static Allocation allocate(long amount,AllocationBasis basis,List<AllocationTarget> targets) {
        money(amount);rule(basis!=null && targets!=null && !targets.isEmpty() && targets.size()<=10000,"COST_ALLOCATION_INVALID");
        rule(basis!=AllocationBasis.DIRECT || targets.size()==1,"COST_DIRECT_TARGET_INVALID");
        Set<String> seen=new HashSet<>();Exact total=Exact.ZERO;String dimension=null;
        for(AllocationTarget target:targets) {
            rule(target!=null && seen.add(target.id),"COST_TARGET_DUPLICATE");
            if(dimension==null)dimension=target.dimension;
            rule(dimension.equals(target.dimension),"COST_WEIGHT_DIMENSION_MISMATCH");
            total=total.add(target.weight);
        }
        rule(total.compareTo(Exact.ZERO)>0,"COST_BASE_ZERO");
        Map<String,Long> shares=new TreeMap<>();Map<String,Exact> exact=new TreeMap<>();Map<String,Exact> remainders=new HashMap<>();long assigned=0;
        for(AllocationTarget target:targets) {
            Exact value=new Exact(amount,1).multiply(target.weight).divide(total);
            long floor=value.numerator.divide(value.denominator).longValue();assigned=Math.addExact(assigned,floor);
            shares.put(target.id,floor);exact.put(target.id,value);remainders.put(target.id,value.subtract(new Exact(floor,1)));
        }
        List<String> order=new ArrayList<>(shares.keySet());
        order.sort((a,b)->{int cmp=remainders.get(b).compareTo(remainders.get(a));return cmp==0?a.compareTo(b):cmp;});
        long remaining=amount-assigned;rule(remaining>=0 && remaining<targets.size(),"COST_RECONCILIATION_FAILED");
        for(int i=0;i<remaining;i++)shares.put(order.get(i),shares.get(order.get(i))+1);
        return new Allocation(amount,basis,shares,exact);
    }
    public static final class Landed {
        public final long purchaseAmount,directFees,totalAmount,quantityMilli;
        public final Exact unitCost;
        private Landed(long purchase,long fees,long quantity) {
            purchaseAmount=money(purchase);directFees=money(fees);quantityMilli=quantity;
            rule(quantity>0 && quantity<=1_000_000_000_000L,"COST_QUANTITY_INVALID");
            totalAmount=money(Math.addExact(purchase,fees));unitCost=new Exact(totalAmount,1).multiply(new Exact(1000,quantity));
        }
    }
    /** Missing purchase amount is unknown, never zero. No allocation of rejected units is inferred. */
    public static Landed landed(Long purchaseAmount,long fees,long retainedQuantityMilli) {
        rule(purchaseAmount!=null,"COST_PURCHASE_UNKNOWN");return new Landed(purchaseAmount,fees,retainedQuantityMilli);
    }
    public static final class Horizon {
        public final String store;
        public final LocalDate from,to;
        public Horizon(String store,LocalDate from,LocalDate to) {
            this.store=id(store);rule(from!=null && to!=null && !to.isBefore(from) && from.getYear()>=1900 && to.getYear()<=9998,"COST_PERIOD_INVALID");this.from=from;this.to=to;
        }
        public boolean same(Horizon other) {return other!=null && store.equals(other.store) && from.equals(other.from) && to.equals(other.to);}
        public boolean annual() {return !to.plusDays(1).isBefore(from.plusYears(1));}
    }
    public static final class Reference {
        public final String version,method;
        public final Horizon horizon;
        public final LocalDate effective;
        public final long operatingCharges,landedBase;
        public final Exact k;
        public final boolean shortHorizon;
        public Reference(String version,String method,Horizon chargeScope,Horizon baseScope,long charges,long base,LocalDate effective) {
            this.version=id(version);this.method=id(method);
            rule(chargeScope!=null && chargeScope.same(baseScope),"COST_REFERENCE_SCOPE_MISMATCH");
            money(charges);money(base);rule(base>0,"COST_BASE_ZERO");
            rule(method.equals("BUDGET_ANNUAL") || method.equals("ROLLING_ACTUAL"),"COST_REFERENCE_METHOD_INVALID");
            rule(effective!=null && (method.equals("BUDGET_ANNUAL")?
                !effective.isBefore(chargeScope.from) && !effective.isAfter(chargeScope.to):effective.isAfter(chargeScope.to)),"COST_REFERENCE_EFFECTIVE_INVALID");
            horizon=chargeScope;this.effective=effective;operatingCharges=charges;landedBase=base;k=new Exact(charges,base);shortHorizon=!horizon.annual();
        }
    }
    public static final class Quote {
        public final Exact cd1,operatingShare,cc2Estimated,suggestedSource,commercialMargin,estimatedContribution;
        public final long suggestedRounded,ownerPrice;
        public final String referenceVersion;
        private Quote(Exact cd1,Exact operating,Exact cc2,Exact suggested,long rounded,long owner,String version) {
            this.cd1=cd1;operatingShare=operating;cc2Estimated=cc2;suggestedSource=suggested;suggestedRounded=rounded;ownerPrice=owner;referenceVersion=version;
            commercialMargin=new Exact(owner,1).subtract(cd1);estimatedContribution=new Exact(owner,1).subtract(cc2);
        }
    }
    public enum MarginKind { MARKUP_PERCENT, FIXED }
    public static Quote quote(String store,LocalDate on,Exact unitCd1,Reference reference,MarginKind kind,Exact margin,long roundingStep,RoundingMode rounding,long ownerPrice) {
        id(store);money(ownerPrice);rule(reference!=null && store.equals(reference.horizon.store),"COST_REFERENCE_STORE_MISMATCH");
        rule(on!=null && !on.isBefore(reference.effective),"COST_REFERENCE_NOT_EFFECTIVE");
        rule(unitCd1!=null && unitCd1.compareTo(Exact.ZERO)>=0 && margin!=null && margin.compareTo(Exact.ZERO)>=0 && kind!=null,"COST_QUOTE_INVALID");
        Exact operating=unitCd1.multiply(reference.k);Exact cc2=unitCd1.add(operating);
        Exact suggested=kind==MarginKind.MARKUP_PERCENT?cc2.multiply(Exact.ONE.add(margin.divide(new Exact(100,1)))):cc2.add(margin);
        return new Quote(unitCd1,operating,cc2,suggested,suggested.roundTo(roundingStep,rounding),ownerPrice,reference.version);
    }
    public static Exact observedDelta(Reference reference,Horizon chargeScope,Horizon baseScope,long charges,long base) {
        rule(reference!=null && chargeScope!=null && chargeScope.same(baseScope) && reference.horizon.store.equals(chargeScope.store),"COST_REFERENCE_SCOPE_MISMATCH");
        money(charges);money(base);rule(base>0,"COST_BASE_ZERO");return new Exact(charges,base).subtract(reference.k);
    }
    public static boolean exceedsThreshold(Exact delta,Exact thresholdPercentagePoints) {
        rule(delta!=null && thresholdPercentagePoints!=null && thresholdPercentagePoints.compareTo(Exact.ZERO)>=0,"COST_THRESHOLD_INVALID");
        Exact absolute=new Exact(delta.numerator.abs(),delta.denominator);
        return absolute.multiply(new Exact(100,1)).compareTo(thresholdPercentagePoints)>0;
    }
    public static final class Layer {
        public final String id,store,product;
        public final LocalDate received;
        public final long remainingMilli;
        public final Exact unitCd1;
        public Layer(String id,String store,String product,LocalDate received,long remainingMilli,Exact unitCd1) {
            this.id=CostEngine.id(id);this.store=CostEngine.id(store);this.product=CostEngine.id(product);
            rule(received!=null && remainingMilli>=0 && remainingMilli<=1_000_000_000_000L,"COST_LAYER_INVALID");
            rule(unitCd1!=null && unitCd1.compareTo(Exact.ZERO)>=0,"COST_PURCHASE_UNKNOWN");this.received=received;this.remainingMilli=remainingMilli;this.unitCd1=unitCd1;
        }
    }
    public enum ValuationMethod { WEIGHTED_AVERAGE, FIFO, SPECIFIC }
    public static final class Valuation {
        public final ValuationMethod method;
        public final Exact total,unitCost;
        public final Map<String,Long> consumedMilli;
        private Valuation(ValuationMethod method,Exact total,long qty,Map<String,Long> consumed) {
            this.method=method;this.total=total;unitCost=total.multiply(new Exact(1000,qty));consumedMilli=Collections.unmodifiableMap(new TreeMap<>(consumed));
        }
    }
    /** Pure simulation of a withdrawal. Does not alter layers, movements or historical valuations. */
    public static Valuation value(String store,String product,long quantityMilli,List<Layer> layers,ValuationMethod method,String specificId) {
        id(store);id(product);rule(quantityMilli>0 && quantityMilli<=1_000_000_000_000L && layers!=null && !layers.isEmpty() && layers.size()<=10000 && method!=null,"COST_VALUATION_INVALID");
        List<Layer> ordered=new ArrayList<>();Set<String> ids=new HashSet<>();BigInteger available=BigInteger.ZERO;Exact fullValue=Exact.ZERO;
        for(Layer layer:layers) {
            rule(layer!=null && store.equals(layer.store) && product.equals(layer.product),"COST_LAYER_SCOPE_MISMATCH");
            rule(ids.add(layer.id),"COST_LAYER_DUPLICATE");
            available=available.add(BigInteger.valueOf(layer.remainingMilli));fullValue=fullValue.add(layer.unitCd1.multiply(new Exact(layer.remainingMilli,1000)));ordered.add(layer);
        }
        rule(available.compareTo(BigInteger.valueOf(quantityMilli))>=0,"COST_INSUFFICIENT_STOCK");
        if(method==ValuationMethod.WEIGHTED_AVERAGE) {
            Exact total=fullValue.multiply(new Exact(BigInteger.valueOf(quantityMilli),available));
            return new Valuation(method,total,quantityMilli,Collections.emptyMap());
        }
        if(method==ValuationMethod.SPECIFIC) {
            rule(specificId!=null,"COST_SPECIFIC_REQUIRED");ordered.removeIf(layer->!layer.id.equals(specificId));
            rule(ordered.size()==1 && ordered.get(0).remainingMilli>=quantityMilli,"COST_SPECIFIC_UNAVAILABLE");
        } else ordered.sort(Comparator.comparing((Layer l)->l.received).thenComparing(l->l.id));
        long needed=quantityMilli;Exact total=Exact.ZERO;Map<String,Long> consumed=new TreeMap<>();
        for(Layer layer:ordered) {
            long take=Math.min(needed,layer.remainingMilli);
            if(take>0) {consumed.put(layer.id,take);total=total.add(layer.unitCd1.multiply(new Exact(take,1000)));needed-=take;}
            if(needed==0)break;
        }
        rule(needed==0,"COST_INSUFFICIENT_STOCK");return new Valuation(method,total,quantityMilli,consumed);
    }
}
