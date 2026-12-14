package dev.remoteaccess.app.control

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AccessibilityResultTest {
    @Test
    fun distinguishesAnEmptyTreeFromOversizedPayload() {
        assertEquals(AccessibilityRefusal.EMPTY_TREE, snapshotRefusal(0))
        assertEquals(AccessibilityRefusal.PAYLOAD_TOO_LARGE, snapshotRefusal(1, MAX_SNAPSHOT_PAYLOAD_BYTES + 1))
        assertNull(snapshotRefusal(1, MAX_SNAPSHOT_PAYLOAD_BYTES))
    }

    @Test
    fun diagnosticsContainOnlyTheOperationAndClassifiedCause() {
        val cases =
            mapOf(
                AccessibilityRefusal.NO_ACTIVE_WINDOW to "no_active_window",
                AccessibilityRefusal.ROOT_NOT_VISIBLE to "root_not_visible",
                AccessibilityRefusal.WINDOW_CHANGED to "window_changed",
                AccessibilityRefusal.EMPTY_TREE to "empty_tree",
                AccessibilityRefusal.PAYLOAD_TOO_LARGE to "payload_too_large",
                AccessibilityRefusal.POLICY_BLOCKED to "policy_blocked",
                AccessibilityRefusal.EXCEPTION to "exception",
            )
        assertEquals(AccessibilityRefusal.entries.toSet(), cases.keys)
        for ((refusal, cause) in cases) {
            assertEquals("op=snapshot cause=$cause", refusal.diagnostic(query = false))
            assertEquals("op=query cause=$cause", refusal.diagnostic(query = true))
        }
    }
}
