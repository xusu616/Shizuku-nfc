package org.shizuku.nfc.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpringMotionPolicyTest {
    @Test
    fun defaultKeepsExistingSpringBehavior() {
        val settings = SpringSettings()
        assertFalse(settings.removeExtraSprings)
        assertTrue(settings.transitionSpec<Float>() is SpringSpec<*>)
    }

    @Test
    fun reducedMotionIsLinearButHighlightStillUsesConfiguredSpring() {
        val settings = SpringSettings(dampingRatio = 0.5f, stiffness = 300f, removeExtraSprings = true, disableNarrowRailSpring = true)
        val animation = TargetBasedAnimation(settings.transitionSpec<Float>(), Float.VectorConverter, 0f, 100f)
        assertEquals(25f, animation.getValueFromNanos(75_000_000L), 0.001f)
        assertEquals(75f, animation.getValueFromNanos(225_000_000L), 0.001f)
        assertEquals(0.5f, settings.spec<Float>().dampingRatio, 0f)
        assertEquals(300f, settings.spec<Float>().stiffness, 0f)
    }

    @Test
    fun hiddenChildDoesNotDisableNewSprings() {
        val settings = SpringSettings(removeExtraSprings = true, disableNarrowRailSpring = false)
        assertFalse(settings.extraSpringsDisabled)
        assertTrue(settings.transitionSpec<Float>() is SpringSpec<*>)
        assertFalse(settings.cardSpec<Float>() is SpringSpec<*>)
    }

    @Test
    fun railSwitchPreservesDrawerOpeningAndClosingSprings() {
        val settings = SpringSettings(removeExtraSprings = true, disableNarrowRailSpring = true)
        assertFalse(settings.contentInsetSpec<Float>(false, false, true) is SpringSpec<*>)
        assertTrue(settings.contentInsetSpec<Float>(false, true, true) is SpringSpec<*>)
        assertTrue(settings.contentInsetSpec<Float>(true, false, true) is SpringSpec<*>)
        assertFalse(settings.contentInsetSpec<Float>(true, false, false) is SpringSpec<*>)
    }

    @Test
    fun showCardUsesSpringOnlyWhenBothSwitchesAreEnabled() {
        for (parent in listOf(false, true)) {
            for (child in listOf(false, true)) {
                val settings = SpringSettings(removeExtraSprings = child, disableNarrowRailSpring = parent)
                assertEquals(parent && child, settings.cardSpec<Float>() is SpringSpec<*>)
                assertEquals(parent && child, settings.extraSpringsDisabled)
                assertEquals(!parent, settings.railSpec<Float>() is SpringSpec<*>)
            }
        }
    }

    @Test
    fun sidebarSwitchIsIndependentInAllEightCombinations() {
        for (sidebar in listOf(false, true)) {
            for (parent in listOf(false, true)) {
                for (child in listOf(false, true)) {
                    val settings = SpringSettings(removeExtraSprings = child, disableNarrowRailSpring = parent)
                    assertEquals(sidebar, settings.contentInsetSpec<Float>(false, true, sidebar) is SpringSpec<*>)
                    assertEquals(sidebar, settings.contentInsetSpec<Float>(true, false, sidebar) is SpringSpec<*>)
                    assertEquals(!parent, settings.contentInsetSpec<Float>(false, false, sidebar) is SpringSpec<*>)
                    assertEquals(parent && child, settings.extraSpringsDisabled)
                }
            }
        }
    }
}
