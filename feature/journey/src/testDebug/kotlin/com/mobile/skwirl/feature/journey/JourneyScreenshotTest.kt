package com.mobile.skwirl.feature.journey

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.captureRoboImage
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.journey.checkpoints.AlongTheWay
import com.mobile.skwirl.feature.journey.checkpoints.CheckpointDetail
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDeparture
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDraft
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import com.mobile.skwirl.feature.journey.departure.DepartureSlotPicker
import com.mobile.skwirl.feature.journey.route.rememberRouteFormat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-rUS-w393dp-h852dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JourneyScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val directory = File(System.getProperty("roborazzi.output.dir") ?: "src/test/screenshots").absoluteFile

    @Test
    fun tripAtAGlance() {
        val plan = runBlocking { timelineSamplePlan() }
        pinTimeFormat()
        compose.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = true) {
                JourneyPlanner(
                    state = JourneyUiState(TimelineSampleDraft, PlanningState.Ready(plan)),
                    actions = JourneyActions(now = { TimelineSampleDeparture }),
                    modifier = Modifier.testTag("planner"),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("planner").captureRoboImage(File(directory, "journey-trip-at-a-glance.png"))
    }

    @Test
    fun alongTheWay() {
        val plan = runBlocking { timelineSamplePlan() }
        val evaluation = plan.initialEvaluation
        val selected = evaluation.checkpoints.first().checkpointId

        pinTimeFormat()
        compose.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = true) {
                Surface(Modifier.fillMaxSize().testTag("timeline"), color = SkwirlTheme.colors.sheet) {
                    Column(
                        modifier = Modifier.padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        AlongTheWay(evaluation, TimelineSampleDraft, selected, {})
                        CheckpointDetail(evaluation, TimelineSampleDraft, selected, Modifier.journeySheetItem())
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("timeline").captureRoboImage(File(directory, "journey-along-the-way.png"))
    }

    @Test
    fun departurePicker() {
        val anchor = TimelineSampleDeparture.atZone(checkNotNull(TimelineSampleDraft.origin).timeZone)
        pinTimeFormat()
        compose.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = true) {
                DepartureSlotPicker(
                    anchor = anchor,
                    today = anchor.toLocalDate(),
                    selectedSlot = 0,
                    format = rememberRouteFormat(),
                    select = {},
                    dismiss = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage(File(directory, "journey-departure-picker.png"))
    }

    private fun pinTimeFormat() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
    }
}
