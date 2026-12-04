package cm.multicommerce.client;
import java.time.LocalDate;
import java.util.*;
import java.nio.charset.*;
/** Pure policies shared by production and JVM tests. */
public final class GovernancePolicy {
 private GovernancePolicy(){}
 public static String label(String s){if(s==null)throw new IllegalArgumentException("INVALID_TEXT");String v=s.trim();if(v.isEmpty()||v.length()>120||v.chars().anyMatch(c->c<32))throw new IllegalArgumentException("INVALID_TEXT");return v;}
 public static int months(String cadence){switch(cadence){case "ONCE":return 0;case "MONTHLY":return 1;case "QUARTERLY":return 3;case "YEARLY":return 12;default:throw new IllegalArgumentException("EXPENSE_CADENCE");}}
 public static List<String> dueDates(String first,String cadence,String through){LocalDate a=LocalDate.parse(first),end=LocalDate.parse(through);int m=months(cadence);List<String> result=new ArrayList<>();for(int i=0;i<241;i++){LocalDate d=m==0?a:a.plusMonths((long)i*m);if(d.isAfter(end))break;result.add(d.toString());if(m==0)break;if(i==240)throw new IllegalArgumentException("EXPENSE_HORIZON_TOO_LONG");}return result;}
 public static boolean occurrence(String first,String cadence,String due){LocalDate a=LocalDate.parse(first),d=LocalDate.parse(due);if(d.isBefore(a))return false;int m=months(cadence);if(m==0)return a.equals(d);long n=java.time.temporal.ChronoUnit.MONTHS.between(a.withDayOfMonth(1),d.withDayOfMonth(1));return n%m==0&&a.plusMonths(n).equals(d);}
 public static String filename(String raw,String mime){String n=raw==null?"document":raw.replace('\\','_').replace('/','_').replaceAll("[\\p{Cntrl}]","_").trim();if(n.length()>100)n=n.substring(0,100);String ext=mime.equals("application/pdf")?".pdf":mime.equals("text/csv")?".csv":".txt";if(!n.toLowerCase(Locale.ROOT).endsWith(ext))n+=ext;return n;}
 public static void document(byte[] b,String mime){if(b==null||b.length==0||b.length>8388608)throw new IllegalArgumentException("DOCUMENT_SIZE");if("application/pdf".equals(mime)){if(b.length<12||!new String(b,0,5,StandardCharsets.US_ASCII).equals("%PDF-")||!new String(b,Math.max(0,b.length-2048),Math.min(2048,b.length),StandardCharsets.ISO_8859_1).contains("%%EOF"))throw new IllegalArgumentException("DOCUMENT_SIGNATURE");}else if("text/plain".equals(mime)||"text/csv".equals(mime)){try{String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(b)).toString();if(s.indexOf(0)>=0)throw new IllegalArgumentException("DOCUMENT_SIGNATURE");}catch(CharacterCodingException e){throw new IllegalArgumentException("DOCUMENT_UTF8");}}else throw new IllegalArgumentException("DOCUMENT_TYPE");}
}
