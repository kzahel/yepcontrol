package dev.remoteaccess.app.control

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UiSelectorTest {
    @Test
    fun acceptsStandaloneFocusFlagsAndCombinesThemWithOtherConditions() {
        val focused = UiSelector.parse("""{"focused":true}""")
        assertEquals(setOf("focused"), focused.keys().asSequence().toSet())
        assertEquals(true, focused.get("focused"))
        assertEquals(false, UiSelector.parse("""{"focusable":false}""").get("focusable"))

        val combined = UiSelector.parse("""{"name":"Developer","match":"contains","enabled":true,"focused":false,"focusable":true}""")
        assertEquals("Developer", combined.get("name"))
        assertEquals("contains", combined.get("match"))
        assertEquals(true, combined.get("enabled"))
        assertEquals(false, combined.get("focused"))
        assertEquals(true, combined.get("focusable"))
    }

    @Test
    fun rejectsNonBooleanFocusValuesAndUnknownFields() {
        for (key in listOf("focused", "focusable")) {
            for (value in listOf("null", "0", "1", "\"true\"", "[]", "{}")) {
                assertFailsWith<IllegalArgumentException> { UiSelector.parse("""{"name":"Developer","$key":$value}""") }
            }
        }
        assertFailsWith<IllegalArgumentException> { UiSelector.parse("""{"focused":true,"unknown":true}""") }
    }
}
