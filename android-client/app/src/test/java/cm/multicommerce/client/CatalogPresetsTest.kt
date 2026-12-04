package cm.multicommerce.client
import org.junit.Assert.*
import org.junit.Test

/** VF-4 (§1.5) : les valeurs de variante pré-chargées sont proposées selon l'attribut choisi. */
class CatalogPresetsTest {
 @Test fun clothingSizesForTaille(){assertEquals(CatalogPresets.clothingSizes,CatalogPresets.variantValueChoices("Taille"))}
 @Test fun shoeSizesForPointure(){assertEquals(CatalogPresets.shoeSizes,CatalogPresets.variantValueChoices("Pointure"))}
 @Test fun pointureNeverFallsIntoClothingSizes(){assertNotEquals(CatalogPresets.clothingSizes,CatalogPresets.variantValueChoices("Pointure enfant"))}
 @Test fun colorsForCouleur(){assertEquals(CatalogPresets.colors,CatalogPresets.variantValueChoices("Couleur"))}
 @Test fun materialsForMatiereWithAccent(){assertEquals(CatalogPresets.materials,CatalogPresets.variantValueChoices("Matière"))}
 @Test fun attributeMatchingIgnoresCaseAndSpaces(){assertEquals(CatalogPresets.clothingSizes,CatalogPresets.variantValueChoices("  TAILLE "))}
 @Test fun unknownAttributeStaysFreeText(){assertNull(CatalogPresets.variantValueChoices("Segment"))}
 @Test fun blankAttributeStaysFreeText(){assertNull(CatalogPresets.variantValueChoices(""))}
}
