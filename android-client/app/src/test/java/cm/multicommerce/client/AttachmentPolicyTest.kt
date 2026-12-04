package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** VF-5 : politique pure du mécanisme unique d'attaches photo. */
class AttachmentPolicyTest {

    @Test fun everyEntityHasAHotRight() {
        assertEquals("catalog.write",AttachmentPolicy.permissionFor("PRODUCT"))
        assertEquals("buy.write",AttachmentPolicy.permissionFor("SUPPLY"))
        assertEquals("buy.write",AttachmentPolicy.permissionFor("ORDER"))
        assertEquals("buy.write",AttachmentPolicy.permissionFor("SUPPLIER"))
        assertEquals("cost.write",AttachmentPolicy.permissionFor("CHARGE"))
        assertEquals("stock.hold",AttachmentPolicy.permissionFor("RISK"))
        assertEquals(setOf("PRODUCT","SUPPLY","ORDER","SUPPLIER","CHARGE","RISK"),AttachmentPolicy.ENTITIES)
    }

    @Test fun unknownEntityIsRefused() {
        try {AttachmentPolicy.permissionFor("INVOICE");fail("Une entité inconnue doit être refusée")}
        catch(expected: IllegalStateException) {assertEquals("ATTACHMENT_ENTITY_UNKNOWN",expected.message)}
    }

    @Test fun relativePathIsConfinedToTheStorePhotoFolder() {
        assertTrue(AttachmentPolicy.isValidRelativePath("photos/boutique-1/abc.jpg","boutique-1"))
        assertFalse(AttachmentPolicy.isValidRelativePath("photos/autre/abc.jpg","boutique-1"))
        assertFalse(AttachmentPolicy.isValidRelativePath("photos/boutique-1/sous/abc.jpg","boutique-1"))
        assertFalse(AttachmentPolicy.isValidRelativePath("photos/boutique-1/../abc.jpg","boutique-1"))
        assertFalse(AttachmentPolicy.isValidRelativePath("photos/boutique-1/abc.png","boutique-1"))
        assertFalse(AttachmentPolicy.isValidRelativePath("/photos/boutique-1/abc.jpg","boutique-1"))
        assertFalse(AttachmentPolicy.isValidRelativePath("photos\\boutique-1\\abc.jpg","boutique-1"))
    }

    @Test fun captionIsTrimmedAndBounded() {
        assertEquals("Facture EDF",AttachmentPolicy.cleanCaption("  Facture EDF  "))
        assertEquals("",AttachmentPolicy.cleanCaption("   "))
        try {AttachmentPolicy.cleanCaption("x".repeat(AttachmentPolicy.MAX_CAPTION+1));fail("Légende trop longue refusée")}
        catch(expected: IllegalArgumentException) {assertEquals("ATTACHMENT_CAPTION_TOO_LONG",expected.message)}
    }

    @Test fun sha256ShapeIsStrict() {
        assertTrue(AttachmentPolicy.isValidSha256("a".repeat(64)))
        assertTrue(AttachmentPolicy.isValidSha256("0123456789abcdef".repeat(4)))
        assertFalse(AttachmentPolicy.isValidSha256("A".repeat(64)))
        assertFalse(AttachmentPolicy.isValidSha256("a".repeat(63)))
        assertFalse(AttachmentPolicy.isValidSha256("g".repeat(64)))
    }
}
