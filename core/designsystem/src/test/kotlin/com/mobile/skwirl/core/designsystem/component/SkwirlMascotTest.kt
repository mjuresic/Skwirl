package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SkwirlMascotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun reducedMotionShowsTheFinalFrameImmediately() {
        lateinit var progress: () -> Float
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                progress = rememberSkwirlMascotEntrance(visible = true)
                SkwirlMascot(size = 64.dp, progress = progress)
            }
        }

        rule.runOnIdle { assertEquals(1f, progress()) }
    }

    @Test
    fun enablingReducedMotionFinishesTheEntranceWithoutReplayingIt() {
        var reduced by mutableStateOf(false)
        lateinit var progress: () -> Float
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SkwirlTheme(reduceMotion = reduced) {
                progress = rememberSkwirlMascotEntrance(visible = true)
                SkwirlMascot(size = 64.dp, progress = progress)
            }
        }

        rule.mainClock.advanceTimeBy(80)
        rule.runOnIdle {
            assertTrue(progress() > 0f && progress() < 1f)
            reduced = true
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle {
            assertEquals(1f, progress())
            reduced = false
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { assertEquals(1f, progress()) }
    }

    @Test
    fun illustrationContributesNoSemantics() {
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                val progress = rememberSkwirlMascotEntrance(visible = true)
                Box(Modifier.testTag("illustrationSlot")) {
                    SkwirlMascot(size = 64.dp, progress = progress)
                }
            }
        }

        // Decorative: nothing in the slot may be announced or focused (no description, text, role or actions).
        fun SemanticsNode.flatten(): List<SemanticsNode> = listOf(this) + children.flatMap { it.flatten() }
        val announced =
            rule
                .onNodeWithTag("illustrationSlot", useUnmergedTree = true)
                .fetchSemanticsNode()
                .children
                .flatMap { it.flatten() }
                .filter { node ->
                    node.config.contains(SemanticsProperties.ContentDescription) ||
                        node.config.contains(SemanticsProperties.Text) ||
                        node.config.contains(SemanticsProperties.Role) ||
                        node.config.contains(SemanticsActions.OnClick)
                }
        assertTrue(announced.isEmpty())
    }

    @Test
    fun compactHeightAndLargeTextLeaveRoomForContent() {
        var fontScale by mutableFloatStateOf(1f)
        var roomAtNormalHeight = false
        var roomAtCompactHeight = true
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                roomAtNormalHeight = hasSkwirlMascotRoom(720.dp)
                roomAtCompactHeight = hasSkwirlMascotRoom(360.dp)
            }
        }

        rule.runOnIdle {
            assertTrue(roomAtNormalHeight)
            assertFalse(roomAtCompactHeight)
            fontScale = 2f
        }
        rule.runOnIdle { assertFalse(roomAtNormalHeight) }
    }
}
