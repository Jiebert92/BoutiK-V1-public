package cm.multicommerce.client;
import java.util.*;
/** Product rules determine routing; no heuristic based on the name or shop type. */
public final class PreparationPolicy {
 private PreparationPolicy(){}
 private static void rule(boolean ok,String code){if(!ok)throw new IllegalArgumentException(code);}
 public static String label(String value){rule(value!=null,"INVALID_TEXT");String clean=value.trim();rule(!clean.isEmpty()&&clean.length()<=80,"INVALID_TEXT");return clean;}
 public static String route(boolean requiresPreparation,boolean stationPreparation,boolean active){rule(active&&requiresPreparation==stationPreparation,"PREPARATION_STATION_INVALID");return requiresPreparation?"KITCHEN":"BAR";}
 public static void revision(long expected,long actual){rule(expected==actual,"PREPARATION_RULE_CHANGED");}
 public static String next(boolean requiresPreparation,String status){
  switch(status){case "ORDERED":return requiresPreparation?"PREPARING":"SERVED";case "PREPARING":rule(requiresPreparation,"SECTOR_ORDER_TRANSITION");return "READY";case "READY":rule(requiresPreparation,"SECTOR_ORDER_TRANSITION");return "SERVED";default:return null;}
 }
 public static boolean queue(boolean requiresPreparation,String status){return requiresPreparation&&Arrays.asList("ORDERED","PREPARING","READY").contains(status);}
}
