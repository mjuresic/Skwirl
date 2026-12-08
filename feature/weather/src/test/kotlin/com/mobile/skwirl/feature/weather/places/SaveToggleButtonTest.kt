package com.mobile.skwirl.feature.weather.places

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The app bar's bookmark: names the place, speaks its state, 48 dp, toggles. */
@RunWith(RobolectricTestRunner::class)
class SaveToggleButtonTest {
    @get:Rule
    val rule = createComposeRule()

    private fun state(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    @Test
    fun labelsAndStateFollowSaved() {
        var saved by mutableStateOf(false)
        val toggles = mutableListOf<Boolean>()
        rule.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = true) {
                SaveToggleButton(name = "Split", isSaved = saved, onToggle = {
                    toggles += it
                    saved = it
                }, ink = Color.Black)
            }
        }
        val button = rule.onNodeWithTag(SAVE_TOGGLE_TAG)
        button.assertContentDescriptionEquals("Save Split").assert(state("Not saved")).assertIsOff()

        button.performClick()
        button.assertContentDescriptionEquals("Remove Split from saved").assert(state("Saved")).assertIsOn()
        button.performClick()
        assertEquals(listOf(true, false), toggles)

        val node = button.fetchSemanticsNode()
        with(node.layoutInfo.density) {
            assertTrue(node.touchBoundsInRoot.width.toDp() >= 48.dp && node.touchBoundsInRoot.height.toDp() >= 48.dp)
        }
    }
}
