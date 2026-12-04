package cm.multicommerce.client

import org.junit.Assert.*
import org.junit.Test

/** Supplied device/runtime tests. No Android execution is claimed by source checks. */
class CommerceWorkspaceTest {
    @Test fun stateKeepsCartFiltersAndFormTogether() {
        val state=CommerceWorkspaceState()
        state.cart.value=listOf(CartLine("supply-test","Produit test","unité",1000,100))
        state.stockQuery.value="produit";state.page.intValue=2
        val form=FormSpec("Test",listOf("Quantité"),listOf("1")) {}
        form.values[0]="2";form.error="Erreur de test"
        state.dialog.value=form
        assertEquals(1,state.cart.value.size)
        assertEquals("produit",state.stockQuery.value)
        assertSame(form,state.dialog.value)
        assertEquals("2",state.dialog.value!!.values[0])
        assertEquals("Erreur de test",state.dialog.value!!.error)
    }
    @Test fun clearingSessionClearsFormAndSensitiveReadState() {
        val state=CommerceWorkspaceState()
        val form=FormSpec("Test",listOf("Nom"),listOf("Valeur test")) {}
        state.dialog.value=form;state.invoice.value=org.json.JSONObject().put("test",true)
        state.selectedCustomer.value="customer-test";state.message.value="Message test"
        state.clear()
        assertNull(state.dialog.value);assertNull(state.invoice.value);assertNull(state.selectedCustomer.value)
        assertEquals("",state.message.value);assertEquals("",form.values[0])
        assertTrue(state.cart.value.isEmpty());assertFalse(state.loaded.value)
    }
    @Test fun differentSessionsNeverShareState() {
        val first=CommerceWorkspaceState();val second=CommerceWorkspaceState()
        first.stockQuery.value="secret-test";first.accountTab.value=1
        assertEquals("",second.stockQuery.value);assertEquals(0,second.accountTab.value)
    }
    @Test fun formRejectsMismatchedFields() {
        try {FormSpec("Test",listOf("A","B"),listOf("one")) {};fail("Expected validation")}
        catch(expected: IllegalArgumentException) {assertEquals("FORM_FIELDS_INVALID",expected.message)}
    }
    @Test fun formCopiesDefaultsBeforeEditing() {
        val defaults=listOf("one","two")
        val form=FormSpec("Test",listOf("A","B"),defaults) {}
        form.values[0]="changed"
        assertEquals("one",defaults[0]);assertEquals("changed",form.values[0])
    }
}
