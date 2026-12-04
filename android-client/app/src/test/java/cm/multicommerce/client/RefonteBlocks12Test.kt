package cm.multicommerce.client

import org.junit.Assert.*
import org.junit.Test

class RefonteBlocks12Test {
    @Test fun variantKey_isIndependentFromProductName() {
        val a=linkedMapOf("Couleur" to "Noir","Taille" to "M")
        val b=linkedMapOf("Taille" to "M","Couleur" to "Noir")
        assertEquals(CatalogPolicy.variantKey(a),CatalogPolicy.variantKey(b))
    }

    @Test fun presetValues_areReusableReferenceValues() {
        assertTrue(CatalogPresets.variantValueChoices("Couleur").orEmpty().contains("Noir"))
        assertTrue(CatalogPresets.variantValueChoices("Taille").orEmpty().isNotEmpty())
    }
}
