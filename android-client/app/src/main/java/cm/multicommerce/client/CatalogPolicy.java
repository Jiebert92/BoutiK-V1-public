package cm.multicommerce.client;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Catalogue identity excludes supplier, purchase lot and purchase cost. No Android dependency. */
public final class CatalogPolicy {
    public static final long MAX_QUANTITY_MILLI=1_000_000_000_000L;
    private static final BigInteger MAX=BigInteger.valueOf(MAX_QUANTITY_MILLI);
    private CatalogPolicy() {}
    private static void rule(boolean ok,String code) {if(!ok)throw new IllegalArgumentException(code);}
    public static String label(String value) {
        rule(value!=null && value.length()<=500,"CATALOG_TEXT_INVALID");
        String result=Normalizer.normalize(value,Normalizer.Form.NFC).trim();
        rule(!result.isEmpty() && result.codePoints().noneMatch(Character::isISOControl),"CATALOG_TEXT_INVALID");
        return result;
    }
    public static String optionalLabel(String value) {return value==null || value.trim().isEmpty()?null:label(value);}
    public static String searchKey(String value) {
        String normalized=Normalizer.normalize(label(value),Normalizer.Form.NFKD).replaceAll("\\p{M}+","");
        return normalized.toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
    }
    /** A stable, unambiguous key; a model is an optional attribute, not a mandatory level. */
    public static String variantKey(Map<String,String> attributes) {
        rule(attributes!=null && attributes.size()<=24,"VARIANT_ATTRIBUTES_INVALID");
        TreeMap<String,String> sorted=new TreeMap<>();
        attributes.forEach((key,value)-> {
            String normalizedKey=label(key).toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
            String normalizedValue=label(value).toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
            rule(sorted.putIfAbsent(normalizedKey,normalizedValue)==null,"VARIANT_ATTRIBUTE_DUPLICATE");
        });
        StringBuilder result=new StringBuilder();
        sorted.forEach((key,value)->result.append(key.length()).append(':').append(key)
            .append(value.length()).append(':').append(value));
        return result.toString();
    }
    public static long effectivePrice(long productPrice,Long variantPrice) {
        rule(productPrice>=0 && productPrice<=MAX_QUANTITY_MILLI,"CATALOG_PRICE_INVALID");
        if(variantPrice==null)return productPrice;
        rule(variantPrice>=0 && variantPrice<=MAX_QUANTITY_MILLI,"CATALOG_PRICE_INVALID");
        return variantPrice;
    }
    public static void categoryParent(String category,String parent,Map<String,String> parents) {
        label(category);rule(parents!=null,"CATEGORY_GRAPH_INVALID");
        Set<String> visited=new HashSet<>();visited.add(category);
        String current=parent;
        while(current!=null) {
            rule(visited.add(current),"CATEGORY_CYCLE");
            rule(parents.containsKey(current),"CATEGORY_PARENT_UNKNOWN");
            current=parents.get(current);
        }
    }
    public enum ConversionKind { DETERMINISTIC, ESTIMATED, OBSERVED }
    /** Positive rational number of base units per package. Never use floating point for stock. */
    public static final class Packaging {
        public final String id,product,baseUnit;
        public final long numerator,denominator;
        public final ConversionKind kind;
        public Packaging(String id,String product,String baseUnit,long numerator,long denominator,ConversionKind kind) {
            this.id=label(id);this.product=label(product);this.baseUnit=label(baseUnit);
            rule(numerator>0 && numerator<=MAX_QUANTITY_MILLI && denominator>0 && denominator<=MAX_QUANTITY_MILLI,"CONVERSION_RATIO_INVALID");
            rule(kind!=null,"CONVERSION_KIND_INVALID");
            long gcd=BigInteger.valueOf(numerator).gcd(BigInteger.valueOf(denominator)).longValue();
            this.numerator=numerator/gcd;this.denominator=denominator/gcd;this.kind=kind;
        }
    }
    /** One immutable historical native entry; its spelling is preserved, not replaced by a conversion. */
    public static final class NativePart {
        public final String enteredQuantity,enteredPackaging;
        public final Packaging conversion;
        public NativePart(String enteredQuantity,String enteredPackaging,Packaging conversion) {
            label(enteredQuantity);label(enteredPackaging);rule(conversion!=null,"CONVERSION_REQUIRED");
            parse(enteredQuantity);
            this.enteredQuantity=enteredQuantity;this.enteredPackaging=enteredPackaging;this.conversion=conversion;
        }
    }
    public static final class Conversion {
        public final List<NativePart> nativeParts;
        public final long baseQuantityMilli;
        public final boolean requiresVerification;
        private Conversion(List<NativePart> parts,long qty,boolean verify) {
            nativeParts=Collections.unmodifiableList(new ArrayList<>(parts));baseQuantityMilli=qty;requiresVerification=verify;
        }
        public long stockQuantityMilli() {
            rule(!requiresVerification,"CONVERSION_VERIFICATION_REQUIRED");return baseQuantityMilli;
        }
    }
    private static BigDecimal parse(String input) {
        rule(input!=null && input.length()<=64,"NATIVE_QUANTITY_INVALID");
        String normalized=input.trim().replace(',','.');
        rule(normalized.matches("[0-9]+(?:\\.[0-9]{1,6})?"),"NATIVE_QUANTITY_INVALID");
        BigDecimal value=new BigDecimal(normalized);
        rule(value.signum()>0 && value.compareTo(BigDecimal.valueOf(MAX_QUANTITY_MILLI))<=0,"NATIVE_QUANTITY_INVALID");
        return value;
    }
    /** Exact sum of rational conversions, checked only once at the stock precision boundary. */
    public static Conversion convert(String product,String baseUnit,List<NativePart> parts) {
        label(product);label(baseUnit);rule(parts!=null && !parts.isEmpty() && parts.size()<=50,"NATIVE_PARTS_INVALID");
        BigInteger totalN=BigInteger.ZERO,totalD=BigInteger.ONE;boolean verify=false;
        for(NativePart part:parts) {
            rule(part!=null,"NATIVE_PARTS_INVALID");
            Packaging pack=part.conversion;
            rule(product.equals(pack.product),"PACKAGING_PRODUCT_MISMATCH");
            rule(baseUnit.equals(pack.baseUnit),"CONVERSION_DIMENSION_MISMATCH");
            BigDecimal qty=parse(part.enteredQuantity);
            BigInteger n=qty.unscaledValue().multiply(BigInteger.valueOf(pack.numerator)).multiply(BigInteger.valueOf(1000));
            BigInteger d=BigInteger.TEN.pow(qty.scale()).multiply(BigInteger.valueOf(pack.denominator));
            totalN=totalN.multiply(d).add(n.multiply(totalD));totalD=totalD.multiply(d);
            BigInteger gcd=totalN.gcd(totalD);totalN=totalN.divide(gcd);totalD=totalD.divide(gcd);
            rule(totalN.compareTo(MAX.multiply(totalD))<=0,"CONVERTED_QUANTITY_TOO_LARGE");
            verify|=pack.kind==ConversionKind.ESTIMATED;
        }
        BigInteger[] exact=totalN.divideAndRemainder(totalD);
        rule(exact[1].signum()==0,"CONVERSION_PRECISION_REQUIRED");
        rule(exact[0].signum()>0,"CONVERTED_QUANTITY_INVALID");
        return new Conversion(parts,exact[0].longValue(),verify);
    }
    /** Receipt partitions remain separate; no inferred acceptance or overwritten shortage. */
    public static void receipt(long ordered,long alreadyReceived,long received,long accepted,long refused,long pending) {
        rule(ordered>0 && ordered<=MAX_QUANTITY_MILLI && alreadyReceived>=0 && alreadyReceived<=ordered,"RECEIPT_ORDER_INVALID");
        rule(received>0 && received<=MAX_QUANTITY_MILLI && accepted>=0 && refused>=0 && pending>=0,"RECEIPT_QUANTITY_INVALID");
        BigInteger sum=BigInteger.valueOf(accepted).add(BigInteger.valueOf(refused)).add(BigInteger.valueOf(pending));
        rule(sum.equals(BigInteger.valueOf(received)),"RECEIPT_PARTITION_INVALID");
        rule(BigInteger.valueOf(alreadyReceived).add(BigInteger.valueOf(received)).compareTo(BigInteger.valueOf(ordered))<=0,"RECEIPT_EXCEEDS_ORDER");
    }
}
