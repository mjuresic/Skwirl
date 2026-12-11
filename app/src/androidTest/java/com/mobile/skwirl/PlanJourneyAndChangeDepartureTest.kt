package com.mobile.skwirl

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mobile.skwirl.core.data.di.NetworkModule
import com.mobile.skwirl.core.data.di.OpenMeteoHttp
import com.mobile.skwirl.core.data.di.TimeModule
import com.mobile.skwirl.core.data.journey.RouteProviders
import com.mobile.skwirl.core.domain.journey.RouteProvider
import com.mobile.skwirl.journey.RoutingModule
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.util.concurrent.atomic.AtomicInteger
import com.mobile.skwirl.core.designsystem.R as DesignR
import com.mobile.skwirl.feature.journey.R as JourneyR

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@UninstallModules(NetworkModule::class, RoutingModule::class, TimeModule::class)
class PlanJourneyAndChangeDepartureTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val fixtures = JourneyCujForecasts()
    private val routeRequests = AtomicInteger()

    @BindValue
    @JvmField
    val clock: Clock = fixtures.clock

    @BindValue
    @JvmField
    @OpenMeteoHttp
    val http: OkHttpClient = fixtures.http

    @BindValue
    @JvmField
    val routes: RouteProvider =
        RouteProviders.demo(context.assets, Dispatchers.IO).let { assetFixture ->
            RouteProvider { points ->
                routeRequests.incrementAndGet()
                assetFixture.route(points)
            }
        }

    @Test
    fun planJourneyAndChangeDeparture() {
        assumeTrue("Journey is disabled in this build (-Pskwirl.journey=false)", BuildConfig.JOURNEY_ENABLED)
        hilt.inject()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNode(hasContentDescription(text(R.string.nav_journey)) or hasText(text(R.string.nav_journey))).performClick()
            // The demo preset fills in Krk → Zagreb and plans it straight away.
            plannerItem(hasText(text(JourneyR.string.journey_demo_preset))).performClick()

            // The hero offers "Edit route" once the plan is ready; the results then sit below the map.
            val planned = hasText(text(JourneyR.string.journey_edit_route))
            compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(planned).fetchSemanticsNodes().isNotEmpty() }
            plannerItem(hasText(text(JourneyR.string.journey_route_demo_source))).assertIsDisplayed()
            compose
                .onNodeWithTag("journey-route-schematic", useUnmergedTree = true)
                .performScrollTo()
                .assertIsDisplayed()
                .assertHasNoClickAction()

            val origin = checkpointChip(JourneyR.string.journey_origin, "Krk")
            val destination = checkpointChip(JourneyR.string.journey_destination, "Zagreb")
            stripItem(origin and risk(DesignR.string.ds_hazard_low)).performClick().assertIsSelected()
            val originalEta = arrivalText(stripItem(destination))
            val forecastRequests = fixtures.requests
            assertTrue(forecastRequests > 0)
            assertEquals(1, routeRequests.get())

            changeDeparture()
            stripItem(origin and risk(DesignR.string.ds_hazard_high)).assertIsSelected()
            assertNotEquals(originalEta, arrivalText(stripItem(destination)))
            assertEquals(forecastRequests, fixtures.requests)
            assertEquals(1, routeRequests.get())
        }
    }

    private fun changeDeparture() {
        val slider = hasContentDescription(text(JourneyR.string.journey_adjust_departure))
        // A deliberate drag, as a person makes it: press on the thumb (the first slot), move in small steps, release.
        plannerItem(slider).performTouchInput {
            val thumb = Offset(left + THUMB_INSET.toPx(), centerY)
            down(thumb)
            repeat(DRAG_STEPS) { step ->
                advanceEventTime(DRAG_STEP_MS)
                moveTo(thumb + Offset((centerX * 1.5f - thumb.x) * (step + 1) / DRAG_STEPS, 0f))
            }
            up()
        }
        // The committed announcement waits for the offline evaluation, even if the drag is finished first.
        val announcement = text(JourneyR.string.journey_departure_selected_risk).substringBefore('%').trim()
        val committedRisk = hasText(announcement, substring = true) and risk(DesignR.string.ds_hazard_high)
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(committedRisk).fetchSemanticsNodes().isNotEmpty() }
        plannerItem(committedRisk).assertIsDisplayed()
    }

    private fun plannerItem(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.onNodeWithTag("journey-list").performScrollToNode(matcher)
        return compose.onNode(matcher).performScrollTo()
    }

    /** A checkpoint chip in the "Along the way" strip, which scrolls sideways inside the planner. */
    private fun stripItem(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.onNodeWithTag("journey-list").performScrollToKey("along-the-way")
        compose.onNodeWithTag("along-the-way-strip").performScrollToNode(matcher)
        return compose.onNode(matcher)
    }

    private fun checkpointChip(
        role: Int,
        name: String,
    ): SemanticsMatcher =
        hasContentDescription(context.getString(JourneyR.string.journey_named_checkpoint, text(role), name), substring = true)

    private fun risk(severity: Int): SemanticsMatcher {
        val spoken = context.getString(DesignR.string.ds_hazard_spoken, text(severity))
        return hasText(spoken, substring = true) or hasContentDescription(spoken, substring = true)
    }

    /** The chip reads "title, arrival clock, sky, temperature, risk"; the clock moves with the departure. */
    private fun arrivalText(checkpoint: SemanticsNodeInteraction): String =
        checkpoint
            .fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription]
            .single()

    private fun text(id: Int): String = context.getString(id)

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val DRAG_STEPS = 20
        const val DRAG_STEP_MS = 25L
        val THUMB_INSET = 12.dp
    }
}
