package cm.multicommerce.client;
/** Accounting currency is an identity of the ledger, not a display preference. */
public final class FinancialIntegrity {
 private FinancialIntegrity() {}
 public static boolean paymentMethod(String m) {return "CASH".equals(m)||"MOBILE_MONEY".equals(m)||"CARD".equals(m)||"BANK".equals(m);}
 public static long supplierSigned(String kind,long amount) {
  if(amount<=0||amount>1000000000000L)throw new IllegalArgumentException("INVALID_AMOUNT");
  if("PAYMENT".equals(kind)||"CREDIT".equals(kind))return -amount;
  if("REFUND".equals(kind)||"INVOICE".equals(kind)||"ADJUSTMENT".equals(kind))return amount;
  throw new IllegalArgumentException("COMMERCIAL_SUPPLIER_KIND");
 }
 public static void sameCurrency(String old,String next) {if(old==null||!old.equals(next))throw new IllegalArgumentException("LEDGER_CURRENCY_LOCKED");}
}
