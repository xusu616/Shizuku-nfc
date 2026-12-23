package org.shizuku.nfc.ui

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimatedStartInsetTest {
    @Test
    fun collapsingRailAcceptsSpringOvershootAtDefaultAndLowestDamping() {
        listOf(SpringSettings(), SpringSettings(dampingRatio = SpringSettings.MIN_DAMPING)).forEach { settings ->
            val animation = TargetBasedAnimation(
                animationSpec = settings.spec<Float>(),
                typeConverter = Float.VectorConverter,
                initialValue = 64f,
                targetValue = 0f
            )
            var sawOvershoot = false
            var time = 0L
            while (time <= animation.durationNanos) {
                val inset = animation.getValueFromNanos(time).dp
                // This is the original crash: spring values are signed, padding is not.
                if (inset < 0.dp) {
                    sawOvershoot = true
                    assertThrows(IllegalArgumentException::class.java) { Modifier.padding(start = inset) }
                }
                Modifier.animatedStartInset(inset)
                time += 16_000_000L
            }
            assertTrue("The regression must exercise a negative spring frame", sawOvershoot)
        }
    }
}
