package cm.multicommerce.client;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.*;
/** Pure rules shared by the native sector commands. Quantities use milli base units. */
public final class SectorPolicy {
 private SectorPolicy(){}
 private static void rule(boolean ok,String code){if(!ok)throw new IllegalArgumentException(code);}
 public static long quantity(long n,boolean positive){rule(n>=(positive?1:0)&&n<=1_000_000_000_000L,"SECTOR_QUANTITY");return n;}
 public static long remainder(long source,long output,long isolated){quantity(source,true);quantity(output,true);quantity(isolated,false);rule(output<=source&&isolated<=source-output,"SECTOR_CUT_EXCEEDED");return source-output-isolated;}
 public static String identity(String mode,String imei,String serial){
  rule(Set.of("IMEI","SERIAL","BOTH","NA").contains(mode),"SECTOR_IDENTITY_MODE");
  String i=imei.trim(),s=serial.trim();rule(i.length()<=32&&s.length()<=120,"SECTOR_IDENTITY_LENGTH");
  if(mode.equals("IMEI")||mode.equals("BOTH"))rule(i.matches("[0-9]{15}"),"SECTOR_IMEI");else rule(i.isEmpty(),"SECTOR_UNEXPECTED_IMEI");
  if(mode.equals("SERIAL")||mode.equals("BOTH"))rule(!s.isEmpty(),"SECTOR_SERIAL");else rule(s.isEmpty(),"SECTOR_UNEXPECTED_SERIAL");
  return mode.equals("NA")?"N/A":(i+" "+s).trim();
 }
 public static void conservation(String mode,String date,String check){
  rule(Set.of("DATE","PHYSICAL","NA").contains(mode),"SECTOR_CONSERVATION");
  if(mode.equals("DATE")){rule(!date.isBlank(),"SECTOR_DATE_REQUIRED");LocalDate.parse(date);rule(check.isBlank(),"SECTOR_UNEXPECTED_CHECK");}
  else {rule(date.isBlank(),"SECTOR_FALSE_DATE");if(mode.equals("PHYSICAL")){rule(!check.isBlank(),"SECTOR_CHECK_REQUIRED");LocalDate.parse(check);}else rule(check.isBlank(),"SECTOR_UNEXPECTED_CHECK");}
 }
 public static long scaled(long quantity,long portions,long recipeYield){quantity(quantity,true);quantity(portions,true);quantity(recipeYield,true);BigInteger[] v=BigInteger.valueOf(quantity).multiply(BigInteger.valueOf(portions)).divideAndRemainder(BigInteger.valueOf(recipeYield));rule(v[1].signum()==0,"SECTOR_RECIPE_PRECISION");rule(v[0].compareTo(BigInteger.valueOf(1_000_000_000_000L))<=0,"SECTOR_QUANTITY");return quantity(v[0].longValue(),true);}
 public static void orderTransition(String route,String from,String to){
  boolean ok=from.equals("ORDERED")&&(to.equals("CANCELLED")||to.equals("SERVED")&&route.equals("BAR")||to.equals("PREPARING")&&route.equals("KITCHEN")) || from.equals("PREPARING")&&to.equals("READY") || from.equals("READY")&&to.equals("SERVED");rule(ok,"SECTOR_ORDER_TRANSITION");
 }
 public static long packAvailable(List<Long> stocks,List<Long> needs){rule(stocks!=null&&needs!=null&&!stocks.isEmpty()&&stocks.size()==needs.size()&&stocks.size()<=100,"SECTOR_PACK_LINES");long result=Long.MAX_VALUE;for(int i=0;i<stocks.size();i++){quantity(stocks.get(i),false);quantity(needs.get(i),true);result=Math.min(result,stocks.get(i)/needs.get(i));}return result;}
 public static long variance(long theoretical,long observed){quantity(theoretical,false);quantity(observed,false);return observed-theoretical;}
 public static String warrantyEnd(String soldOn,int days){rule(days>=0&&days<=36500,"SECTOR_WARRANTY_DURATION");return LocalDate.parse(soldOn).plusDays(days).toString();}
}
