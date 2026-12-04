package cm.multicommerce.client;
import java.time.LocalDate;
import java.util.*;
/** Pure stock policy; quantities are milli base units, never binary floating point. */
public final class StockPolicy {
 private StockPolicy() {}
 private static void rule(boolean ok,String code){if(!ok)throw new IllegalArgumentException(code);}
 public static long quantity(long q,boolean positive){rule(q>=(positive?1:0)&&q<=1_000_000_000_000L,"STOCK_QUANTITY_INVALID");return q;}
 public static long remaining(long sent,long received,long incident){quantity(sent,true);quantity(received,false);quantity(incident,false);rule(received<=sent&&incident<=sent-received,"STOCK_TRANSFER_OVER_RECEIPT");return sent-received-incident;}
 public static boolean expired(String date,LocalDate today){rule(today!=null,"STOCK_DATE_INVALID");return date!=null&&!date.isEmpty()&&LocalDate.parse(date).isBefore(today);}
 public static void transition(String from,String to){boolean ok=(from.equals("REQUESTED")&&Set.of("ACCEPTED","REJECTED","CANCELLED").contains(to))||(from.equals("ACCEPTED")&&Set.of("DISPATCHED","CANCELLED").contains(to))||(Set.of("DISPATCHED","PARTIAL").contains(from)&&Set.of("PARTIAL","RECEIVED").contains(to));rule(ok,"STOCK_TRANSFER_TRANSITION_INVALID");}
 public static final class Layer {
  public final String id,expiry,received;public final long available;
  public Layer(String id,String expiry,String received,long available){rule(id!=null&&!id.isBlank()&&received!=null,"STOCK_LAYER_INVALID");quantity(available,false);if(expiry!=null&&!expiry.isEmpty())LocalDate.parse(expiry);LocalDate.parse(received);this.id=id;this.expiry=expiry;this.received=received;this.available=available;}
 }
 /** FEFO is a physical recommendation, not a financial valuation method or a silent sale. */
 public static Map<String,Long> fefo(List<Layer> input,long quantity,LocalDate today){
  quantity(quantity,true);rule(input!=null&&input.size()<=10000,"STOCK_SCOPE_INVALID");List<Layer> layers=new ArrayList<>();Set<String> seen=new HashSet<>();
  for(Layer l:input){rule(l!=null&&seen.add(l.id),"STOCK_LAYER_DUPLICATE");if(l.available>0&&!expired(l.expiry,today))layers.add(l);}
  layers.sort(Comparator.comparing((Layer l)->l.expiry==null||l.expiry.isEmpty()?"9999-12-31":l.expiry).thenComparing(l->l.received).thenComparing(l->l.id));
  Map<String,Long> result=new LinkedHashMap<>();long needed=quantity;
  for(Layer l:layers){long take=Math.min(needed,l.available);if(take>0){result.put(l.id,take);needed-=take;}if(needed==0)break;}
  rule(needed==0,"INSUFFICIENT_SOURCE_STOCK");return Collections.unmodifiableMap(result);
 }
}
