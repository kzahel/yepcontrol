package dev.remoteaccess.app.control

import android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
import android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION
import android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD
import android.view.accessibility.AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER
import android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM
import kotlin.test.Test
import kotlin.test.assertEquals

class AccessibilityRootsTest {
    private data class Root(
        val id: Int,
        val visible: Boolean = true,
    )

    private val recycled = mutableListOf<Root>()

    private fun resolver(active: Root?) = AccessibilityRoots({ active }, Root::visible, Root::id) { recycled.add(it) }

    @Test
    fun visibleActiveRootWinsWithoutLookingUpFallbackWindows() {
        val active = Root(1)
        assertEquals(AccessibilityResult.Available(active), resolver(active).select { error("Unexpected window lookup") })
        assertEquals(emptyList(), recycled)
    }

    @Test
    fun missingActiveRootFallsBackToHighestVisibleApplicationLayer() {
        val invisible = Root(4, visible = false)
        val preferred = Root(3)
        val windows: List<AccessibilityRoots.Window<Root>> =
            listOf(
                AccessibilityRoots.Window(1, TYPE_APPLICATION, 1, focused = false) { error("Lower layer root should stay unopened") },
                AccessibilityRoots.Window(3, TYPE_APPLICATION, 3, focused = false) { preferred },
                AccessibilityRoots.Window(4, TYPE_APPLICATION, 4, focused = false) { invisible },
                AccessibilityRoots.Window(5, TYPE_APPLICATION, 5, focused = false) { null },
            )
        assertEquals(AccessibilityResult.Available(preferred), resolver(null).select { windows })
        assertEquals(listOf(invisible), recycled)
    }

    @Test
    fun invisibleActiveRootIsRecycledAndFallbackSkipsNonApplicationWindows() {
        val active = Root(1, visible = false)
        val preferred = Root(2)
        val windows: List<AccessibilityRoots.Window<Root>> =
            listOf(TYPE_ACCESSIBILITY_OVERLAY, TYPE_SYSTEM, TYPE_INPUT_METHOD, TYPE_SPLIT_SCREEN_DIVIDER)
                .mapIndexed { index, type ->
                    AccessibilityRoots.Window<Root>(
                        index + 3,
                        type,
                        9,
                        focused = false,
                    ) { error("Non-application root should stay unopened") }
                } + AccessibilityRoots.Window(preferred.id, TYPE_APPLICATION, 2, focused = false) { preferred }
        assertEquals(AccessibilityResult.Available(preferred), resolver(active).select { windows })
        assertEquals(listOf(active), recycled)
    }

    @Test
    fun equalLayersChooseLowerWindowId() {
        val preferred = Root(1)
        assertEquals(
            AccessibilityResult.Available(preferred),
            resolver(null).select {
                listOf(
                    AccessibilityRoots.Window(2, TYPE_APPLICATION, 8, focused = false) { Root(2) },
                    AccessibilityRoots.Window(1, TYPE_APPLICATION, 8, focused = false) { preferred },
                )
            },
        )
    }

    @Test
    fun equalLayersPreferFocusBeforeWindowId() {
        val focused = Root(2)
        val windows: List<AccessibilityRoots.Window<Root>> =
            listOf(
                AccessibilityRoots.Window(1, TYPE_APPLICATION, 8, focused = false) { error("Unfocused root should stay unopened") },
                AccessibilityRoots.Window(2, TYPE_APPLICATION, 8, focused = true) { focused },
            )
        assertEquals(AccessibilityResult.Available(focused), resolver(null).select { windows })
        assertEquals(emptyList(), recycled)
    }

    @Test
    fun actionRefusesWhenADifferentActiveWindowIsVisibleWithoutLookingUpFallbackWindows() {
        val active = Root(3)
        assertEquals(
            AccessibilityRefusal.WINDOW_CHANGED,
            resolver(active).select(2) { error("A visible active root is authoritative") },
        )
        assertEquals(listOf(active), recycled)
    }

    @Test
    fun actionRefusesWhenAHigherLayerWindowCoversTheObservedWindow() {
        val higher = Root(3)
        val invisibleActive = Root(2, visible = false)
        val windows: List<AccessibilityRoots.Window<Root>> =
            listOf(
                AccessibilityRoots.Window(2, TYPE_APPLICATION, 3, focused = true) { error("Covered root should stay unopened") },
                AccessibilityRoots.Window(3, TYPE_APPLICATION, 9, focused = false) { higher },
            )
        assertEquals(AccessibilityRefusal.WINDOW_CHANGED, resolver(null).select(2) { windows })
        assertEquals(AccessibilityRefusal.WINDOW_CHANGED, resolver(invisibleActive).select(2) { windows })
        assertEquals(listOf(higher, invisibleActive, higher), recycled)
    }

    @Test
    fun actionAcceptsTheObservedWindowWhenItIsTheTopVisibleFallback() {
        val observed = Root(2)
        val invisibleActive = Root(2, visible = false)
        val invisibleHigher = Root(3, visible = false)
        val windows =
            listOf(
                AccessibilityRoots.Window(3, TYPE_APPLICATION, 9, focused = true) { invisibleHigher },
                AccessibilityRoots.Window(2, TYPE_APPLICATION, 3, focused = false) { observed },
            )
        assertEquals(AccessibilityResult.Available(observed), resolver(null).select(2) { windows })
        assertEquals(AccessibilityResult.Available(observed), resolver(invisibleActive).select(2) { windows })
        assertEquals(listOf(invisibleHigher, invisibleActive, invisibleHigher), recycled)
        assertEquals(AccessibilityResult.Available(observed), resolver(observed).select(2) { error("Use the matching active root") })
    }

    @Test
    fun actionRefusesWhenCandidateRootBelongsToAnotherWindow() {
        val other = Root(3)
        assertEquals(
            AccessibilityRefusal.NO_ACTIVE_WINDOW,
            resolver(null).select(2) { listOf(AccessibilityRoots.Window(2, TYPE_APPLICATION, 3, focused = false) { other }) },
        )
        assertEquals(listOf(other), recycled)
    }

    @Test
    fun distinguishesAbsentAndInvisibleRootsWhenFallbackFails() {
        val invisible = Root(1, visible = false)
        val noRoots = listOf(AccessibilityRoots.Window<Root>(2, TYPE_APPLICATION, 3, focused = false) { null })
        assertEquals(AccessibilityRefusal.NO_ACTIVE_WINDOW, resolver(null).select { noRoots })
        assertEquals(AccessibilityRefusal.ROOT_NOT_VISIBLE, resolver(invisible).select { noRoots })
        assertEquals(
            AccessibilityRefusal.ROOT_NOT_VISIBLE,
            resolver(null).select { listOf(AccessibilityRoots.Window(1, TYPE_APPLICATION, 2, focused = false) { invisible }) },
        )
        assertEquals(listOf(invisible, invisible), recycled)
    }

    @Test
    fun recyclesOpenedRootWhenReadingVisibilityThrows() {
        val root = Root(1)
        val resolver = AccessibilityRoots({ root }, { error("Visibility failed") }, Root::id) { recycled.add(it) }
        assertEquals(AccessibilityRefusal.EXCEPTION, resolver.select { emptyList() })
        assertEquals(listOf(root), recycled)
    }
}
