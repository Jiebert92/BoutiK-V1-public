import cm.multicommerce.client.CatalogPolicy;
import cm.multicommerce.client.CatalogPolicy.*;
import java.util.*;

public final class CatalogPolicyChecks {
    static int passed;
    static void yes(boolean value) {if(!value)throw new AssertionError();}
    static void check(String id,Runnable work) {work.run();passed++;System.out.println("PASS "+id);}
    static void denied(String code,Runnable work) {
        try {work.run();throw new AssertionError("Expected "+code);}
        catch(IllegalArgumentException error) {yes(code.equals(error.getMessage()));}
    }
    static Packaging pack(String id,long n,long d,ConversionKind kind) {return new Packaging(id,"p","piece",n,d,kind);}
    static NativePart part(String qty,Packaging pack) {return new NativePart(qty,pack.id,pack);}
    public static void main(String[] args) {
        check("label_unicode",()->yes(CatalogPolicy.label("  Cafe\u0301 ").equals("Café")));
        check("optional_brand",()->yes(CatalogPolicy.optionalLabel(" ")==null));
        check("search_local_alias",()->yes(CatalogPolicy.searchKey("Écrou   HEXAGONAL").equals("ecrou hexagonal")));
        check("control_characters_rejected",()->denied("CATALOG_TEXT_INVALID",()->CatalogPolicy.label("Nom\nSecret")));
        check("variant_order_independent",()->yes(CatalogPolicy.variantKey(Map.of("Couleur","Bleu","Taille","M")).equals(CatalogPolicy.variantKey(Map.of("taille","m","couleur","bleu")))));
        check("variant_accents_are_identity_not_search",()->yes(!CatalogPolicy.variantKey(Map.of("Type","côté")).equals(CatalogPolicy.variantKey(Map.of("Type","cote")))));
        check("variant_no_fake_dimensions",()->yes(CatalogPolicy.variantKey(Map.of()).isEmpty()));
        check("variant_duplicate_normalized_key",()->denied("VARIANT_ATTRIBUTE_DUPLICATE",()->CatalogPolicy.variantKey(Map.of("Taille","M","taille","L"))));
        check("variant_key_not_ambiguous",()->yes(!CatalogPolicy.variantKey(Map.of("a","bc")).equals(CatalogPolicy.variantKey(Map.of("ab","c")))));
        check("product_default_price",()->yes(CatalogPolicy.effectivePrice(100,null)==100));
        check("variant_specific_price",()->yes(CatalogPolicy.effectivePrice(100,125L)==125));
        check("zero_specific_price_not_default",()->yes(CatalogPolicy.effectivePrice(100,0L)==0));
        check("negative_price_denied",()->denied("CATALOG_PRICE_INVALID",()->CatalogPolicy.effectivePrice(-1,null)));
        check("category_cycle_denied",()->denied("CATEGORY_CYCLE",()->CatalogPolicy.categoryParent("a","b",Map.of("b","a"))));
        check("unknown_parent_denied",()->denied("CATEGORY_PARENT_UNKNOWN",()->CatalogPolicy.categoryParent("a","missing",Map.of())));
        check("valid_category_parent",()->{Map<String,String> parents=new HashMap<>();parents.put("root",null);CatalogPolicy.categoryParent("child","root",parents);});
        check("pack_ratio_reduced",()->{Packaging p=pack("box",24,2,ConversionKind.DETERMINISTIC);yes(p.numerator==12 && p.denominator==1);});
        check("zero_denominator_denied",()->denied("CONVERSION_RATIO_INVALID",()->pack("box",12,0,ConversionKind.DETERMINISTIC)));
        check("case_of_twelve",()->yes(CatalogPolicy.convert("p","piece",List.of(part("2",pack("casier",12,1,ConversionKind.DETERMINISTIC)))).stockQuantityMilli()==24000));
        check("mixed_native_packaging",()->{
            NativePart pallet=new NativePart("2","palettes",pack("palette",120,1,ConversionKind.DETERMINISTIC));
            NativePart carton=new NativePart("3","cartons",pack("carton",12,1,ConversionKind.DETERMINISTIC));
            Conversion c=CatalogPolicy.convert("p","piece",List.of(pallet,carton));yes(c.stockQuantityMilli()==276000);yes(c.nativeParts.get(0).enteredPackaging.equals("palettes"));
        });
        check("native_spelling_preserved",()->{NativePart p=part(" 02,500 ",pack("carton",12,1,ConversionKind.DETERMINISTIC));Conversion c=CatalogPolicy.convert("p","piece",List.of(p));yes(c.stockQuantityMilli()==30000);yes(c.nativeParts.get(0).enteredQuantity.equals(" 02,500 "));});
        check("estimated_roll_requires_verification",()->{Conversion c=CatalogPolicy.convert("p","piece",List.of(part("1",pack("roll",100,1,ConversionKind.ESTIMATED))));yes(c.requiresVerification);denied("CONVERSION_VERIFICATION_REQUIRED",c::stockQuantityMilli);});
        check("observed_yield_usable",()->yes(CatalogPolicy.convert("p","piece",List.of(part("1",pack("observed-roll",983,10,ConversionKind.OBSERVED)))).stockQuantityMilli()==98300));
        check("rational_sum_before_rounding",()->yes(CatalogPolicy.convert("p","piece",List.of(part("1",pack("third",1,3,ConversionKind.DETERMINISTIC)),part("2",pack("third",1,3,ConversionKind.DETERMINISTIC)))).stockQuantityMilli()==1000));
        check("no_silent_rounding",()->denied("CONVERSION_PRECISION_REQUIRED",()->CatalogPolicy.convert("p","piece",List.of(part("1",pack("third",1,3,ConversionKind.DETERMINISTIC))))));
        check("wrong_product_denied",()->denied("PACKAGING_PRODUCT_MISMATCH",()->CatalogPolicy.convert("other","piece",List.of(part("1",pack("box",12,1,ConversionKind.DETERMINISTIC))))));
        check("wrong_dimension_denied",()->denied("CONVERSION_DIMENSION_MISMATCH",()->CatalogPolicy.convert("p","metre",List.of(part("1",pack("box",12,1,ConversionKind.DETERMINISTIC))))));
        check("exponent_denied",()->denied("NATIVE_QUANTITY_INVALID",()->part("1e6",pack("box",12,1,ConversionKind.DETERMINISTIC))));
        check("negative_quantity_denied",()->denied("NATIVE_QUANTITY_INVALID",()->part("-1",pack("box",12,1,ConversionKind.DETERMINISTIC))));
        check("overflow_denied",()->denied("CONVERTED_QUANTITY_TOO_LARGE",()->CatalogPolicy.convert("p","piece",List.of(part("1000000000000",pack("box",1000000000000L,1,ConversionKind.DETERMINISTIC))))));
        check("immutable_native_parts",()->{Conversion c=CatalogPolicy.convert("p","piece",List.of(part("1",pack("box",12,1,ConversionKind.DETERMINISTIC))));try {c.nativeParts.clear();throw new AssertionError();}catch(UnsupportedOperationException expected){}});
        check("receipt_partition",()->CatalogPolicy.receipt(10000,0,5000,3000,1000,1000));
        check("receipt_shortage_remains_open",()->CatalogPolicy.receipt(10000,5000,2000,2000,0,0));
        check("receipt_partition_denied",()->denied("RECEIPT_PARTITION_INVALID",()->CatalogPolicy.receipt(10000,0,5000,5000,1,0)));
        check("receipt_over_order_denied",()->denied("RECEIPT_EXCEEDS_ORDER",()->CatalogPolicy.receipt(10000,9000,2000,2000,0,0)));
        System.out.println("TOTAL "+passed);
    }
}
