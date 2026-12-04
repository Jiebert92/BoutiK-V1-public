package cm.multicommerce.client;
import java.math.*;import java.util.*;
/** Exact commercial arithmetic. No stock, payment or catalogue side effect. */
public final class CommercialPolicy {
 private CommercialPolicy(){} private static void rule(boolean ok,String code){if(!ok)throw new IllegalArgumentException(code);}
 public static long amount(long v,boolean positive){rule(v>=(positive?1:0)&&v<=1_000_000_000_000L,"COMMERCIAL_AMOUNT_INVALID");return v;}
 public static long returnedAmount(long originalAmount,long sold,long previouslyReturned,long quantity){
  amount(originalAmount,false);amount(sold,true);amount(previouslyReturned,false);amount(quantity,true);rule(previouslyReturned<=sold&&quantity<=sold-previouslyReturned,"COMMERCIAL_RETURN_EXCEEDED");
  BigInteger total=BigInteger.valueOf(originalAmount),den=BigInteger.valueOf(sold);
  return total.multiply(BigInteger.valueOf(previouslyReturned+quantity)).divide(den).subtract(total.multiply(BigInteger.valueOf(previouslyReturned)).divide(den)).longValue();
 }
 public static long due(long total,long credits,long paid){amount(total,false);amount(credits,false);amount(paid,false);rule(credits<=total,"COMMERCIAL_CREDIT_EXCEEDED");return Math.max(0,total-credits-paid);}
 public static long refundable(long total,long credits,long paid,long refunded){amount(refunded,false);due(total,credits,paid);return Math.max(0,paid-total+credits-refunded);}
 /** Stable largest remainder allocation for a negotiated group or whole basket total. */
 public static Map<String,Long> negotiate(Map<String,Long> original,long target){
  amount(target,true);rule(original!=null&&!original.isEmpty()&&original.size()<=200,"COMMERCIAL_LINES_INVALID");
  List<CostEngine.AllocationTarget> weights=new ArrayList<>();
  original.forEach((id,value)->{amount(value,false);weights.add(new CostEngine.AllocationTarget(id,"FCFA",new CostEngine.Exact(value,1)));});
  return CostEngine.allocate(target,CostEngine.AllocationBasis.PURCHASE_VALUE,weights).shares;
 }
}
