package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTokensTest {
    @Test
    fun onlyAZeroAnimatorScaleMeansReducedMotion() {
        assertTrue(isReducedMotion(0f))
        assertFalse(isReducedMotion(0.5f))
        assertFalse(isReducedMotion(1f))
        assertFalse(isReducedMotion(10f))
    }

    @Test
    fun durationsFollowTheDesignTokens() {
        val motion = SkwirlMotion(reduced = false)

        assertEquals(
            listOf(100, 200, 300, 200),
            listOf(motion.fastMillis, motion.standardMillis, motion.enterMillis, motion.exitMillis),
        )
        assertTrue(motion.standard<Float>() is TweenSpec<Float>)
        assertEquals(4000, motion.settleMillis)
        assertTrue(motion.settle<Float>() is TweenSpec<Float>)
    }

    @Test
    fun reducedMotionZeroesEveryDurationAndSnaps() {
        val motion = SkwirlMotion(reduced = true)

        assertEquals(
            listOf(0, 0, 0, 0),
            listOf(motion.fastMillis, motion.standardMillis, motion.enterMillis, motion.exitMillis),
        )
        assertEquals(0, motion.settleMillis)
        listOf(motion.fast<Float>(), motion.standard(), motion.enter(), motion.exit(), motion.settle()).forEach {
            assertTrue(it is SnapSpec<Float>)
        }
    }
}
