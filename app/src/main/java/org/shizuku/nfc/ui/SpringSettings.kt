package org.shizuku.nfc.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.staticCompositionLocalOf

/** One set of physical parameters for all spring animations in the app. */
data class SpringSettings(
    val dampingRatio: Float = Spring.DampingRatioLowBouncy,
    val stiffness: Float = Spring.StiffnessLow,
    val removeExtraSprings: Boolean = false,
    val disableNarrowRailSpring: Boolean = false
) {
    fun <T> spec(): SpringSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

    val extraSpringsDisabled: Boolean get() = disableNarrowRailSpring && removeExtraSprings

    fun <T> linearSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 300, easing = LinearEasing)

    fun <T> transitionSpec(): FiniteAnimationSpec<T> =
        if (extraSpringsDisabled) linearSpec() else spec()

    fun <T> railSpec(): FiniteAnimationSpec<T> =
        if (disableNarrowRailSpring) linearSpec() else spec()

    fun <T> contentInsetSpec(
        drawerWasExpanded: Boolean,
        drawerExpanded: Boolean,
        sidebarSpringEnabled: Boolean
    ): FiniteAnimationSpec<T> =
        if (drawerWasExpanded || drawerExpanded) {
            if (sidebarSpringEnabled) spec() else linearSpec()
        } else railSpec()

    fun <T> cardSpec(): FiniteAnimationSpec<T> =
        if (extraSpringsDisabled) spec() else linearSpec()

    companion object {
        const val MIN_DAMPING = 0.1f
        const val MAX_DAMPING = 1.5f
        const val DAMPING_STEPS = 27 // 0.05 per interval; includes the default 0.75.
        const val MIN_STIFFNESS = 50f
        const val MAX_STIFFNESS = 1500f
        const val STIFFNESS_STEPS = 28 // 50 per interval; includes the default 200.
    }
}

internal val LocalSpringSettings = staticCompositionLocalOf { SpringSettings() }
