package com.mobile.skwirl

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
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
        RouteProviders.create(accessToken = "", context.assets, Dispatchers.IO, clock).let { assetFixture ->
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
            plannerItem(hasText(text(JourneyR.string.journey_demo_preset))).performClick()
            plannerItem(hasText(text(JourneyR.string.journey_plan))).performClick()

            // The route result has a stable position while its asynchronously loaded contents change.
            compose.onNode(hasScrollToKeyAction()).performScrollToKey("route-summary")
            val demo = hasText(text(JourneyR.string.journey_route_demo_source))
            compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(demo).fetchSemanticsNodes().isNotEmpty() }
            plannerItem(demo).assertIsDisplayed()
            compose
                .onNodeWithTag("journey-route-schematic", useUnmergedTree = true)
                .performScrollTo()
                .assertIsDisplayed()
                .assertHasNoClickAction()

            val origin = hasText(context.getString(JourneyR.string.journey_named_checkpoint, text(JourneyR.string.journey_origin), "Krk"))
            val destination =
                hasText(context.getString(JourneyR.string.journey_named_checkpoint, text(JourneyR.string.journey_destination), "Zagreb"))
            plannerItem(origin and risk(DesignR.string.ds_hazard_low)).performClick().assertIsSelected()
            val originalEta = arrivalText(plannerItem(destination))
            val forecastRequests = fixtures.requests
            assertTrue(forecastRequests > 0)
            assertEquals(1, routeRequests.get())

            changeDeparture()
            plannerItem(origin and risk(DesignR.string.ds_hazard_high)).assertIsSelected()
            assertNotEquals(originalEta, arrivalText(plannerItem(destination)))
            assertEquals(forecastRequests, fixtures.requests)
            assertEquals(1, routeRequests.get())
        }
    }

    private fun changeDeparture() {
        val slider = hasContentDescription(text(JourneyR.string.journey_adjust_departure))
        plannerItem(slider).performTouchInput {
            swipe(start = Offset(left + 1f, centerY), end = Offset(centerX * 1.5f, centerY))
        }
        // The committed announcement waits for the offline evaluation, even if the drag is finished first.
        val announcement = text(JourneyR.string.journey_departure_selected_risk).substringBefore('%').trim()
        val committedRisk = hasText(announcement, substring = true) and risk(DesignR.string.ds_hazard_high)
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(committedRisk).fetchSemanticsNodes().isNotEmpty() }
        plannerItem(committedRisk).assertIsDisplayed()
    }

    private fun plannerItem(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.onNode(hasScrollToKeyAction()).performScrollToNode(matcher)
        return compose.onNode(matcher).performScrollTo()
    }

    private fun risk(severity: Int): SemanticsMatcher =
        hasText(context.getString(DesignR.string.ds_hazard_spoken, text(severity)), substring = true)

    private fun arrivalText(checkpoint: SemanticsNodeInteraction): String {
        val label = text(JourneyR.string.journey_checkpoint_eta).substringBefore('%').trim()
        return checkpoint
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .single { it.text.startsWith(label) }
            .text
    }

    private fun text(id: Int): String = context.getString(id)

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
