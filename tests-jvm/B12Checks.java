import cm.multicommerce.client.CatalogPolicy;
import java.util.List;
import java.util.Map;
public class B12Checks {
    static void require(boolean valid) {if(!valid) throw new AssertionError("B12 scenario failed");}
    static CatalogPolicy.Packaging pack(String id,String sku,String unit,long n,long d) {
        return new CatalogPolicy.Packaging(id,sku,unit,n,d,CatalogPolicy.ConversionKind.DETERMINISTIC);
    }
    static long quantity(String sku,String unit,String qty,CatalogPolicy.Packaging pack) {
        return CatalogPolicy.convert(sku,unit,List.of(new CatalogPolicy.NativePart(qty,pack.id,pack))).stockQuantityMilli();
    }
    public static void main(String[] args) {
        require(CatalogPolicy.variantKey(Map.of("Taille","S","Couleur","Noir")).equals(CatalogPolicy.variantKey(Map.of("couleur","noir","taille","s"))));
        require(!CatalogPolicy.variantKey(Map.of("Taille","S","Couleur","Noir")).equals(CatalogPolicy.variantKey(Map.of("Taille","L","Couleur","Noir"))));
        var palette=pack("palette","biere","bouteille",240,1);
        var casier=pack("casier","biere","bouteille",24,1);
        long incoming=quantity("biere","bouteille","10",palette);
        require(incoming==2400000);
        require(incoming-quantity("biere","bouteille","2",casier)==2352000);
        var roll=pack("rouleau","cable","mètre",983,10);
        require(quantity("cable","mètre","1",roll)==98300);
        require(quantity("cable","mètre","1",roll)-quantity("cable","mètre","12,75",pack("base","cable","mètre",1,1))==85550);
        var nativePart=new CatalogPolicy.NativePart("10","Palette",palette);
        var newPalette=pack("palette","biere","bouteille",264,1);
        require(quantity("biere","bouteille","10",newPalette)==2640000);
        require(CatalogPolicy.convert("biere","bouteille",List.of(nativePart)).stockQuantityMilli()==2400000);
        try {quantity("autre","bouteille","1",casier);throw new AssertionError("Accepted a pack for another SKU");} catch(IllegalArgumentException expected) {}
        System.out.println("B12 production policy scenarios passed");
    }
}
