package org.shizuku.nfc.ui

import android.content.SharedPreferences
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.*
import org.junit.Test

class SpringMotionPolicyTest {
    @Test
    fun freshPreferencesUseModelDefaults() {
        assertEquals(SpringSettings(), UiPreferences.getSpringSettings(ReadOnlyPreferences(emptyMap())))
    }

    @Test
    fun defaultKeepsExistingMotion() {
        val settings = SpringSettings()
        assertTrue(settings.inputSpec<Float>() is SpringSpec<*>)
        assertFalse(settings.cardSpec<Float>() is SpringSpec<*>)
        assertFalse(settings.cardRotationActive)
    }

    @Test
    fun disabledInputSpringIsLinearAndKeepsConfiguredHighlightSpring() {
        val settings = SpringSettings(dampingRatio = 0.5f, stiffness = 300f,
            disableNarrowRailSpring = true, inputSpringEnabled = false)
        val animation = TargetBasedAnimation(settings.inputSpec<Float>(), Float.VectorConverter, 0f, 100f)
        assertEquals(25f, animation.getValueFromNanos(75_000_000L), 0.001f)
        assertEquals(75f, animation.getValueFromNanos(225_000_000L), 0.001f)
        assertEquals(0.5f, settings.spec<Float>().dampingRatio, 0f)
        assertEquals(300f, settings.spec<Float>().stiffness, 0f)
    }

    @Test
    fun hiddenChildrenHaveNoEffect() {
        val settings = SpringSettings(inputSpringEnabled = false,
            cardSpringEnabled = true, cardRotationEnabled = true)
        assertTrue(settings.inputSpringActive)
        assertFalse(settings.cardSpringActive)
        assertFalse(settings.cardRotationActive)
    }

    @Test
    fun allSwitchCombinationsRemainIndependent() {
        for (sidebar in listOf(false, true)) {
            for (parent in listOf(false, true)) {
                for (input in listOf(false, true)) {
                    for (card in listOf(false, true)) {
                        for (rotation in listOf(false, true)) {
                            val settings = SpringSettings(disableNarrowRailSpring = parent,
                                inputSpringEnabled = input, cardSpringEnabled = card, cardRotationEnabled = rotation)
                            assertEquals(!parent || input, settings.inputSpec<Float>() is SpringSpec<*>)
                            assertEquals(parent && card, settings.cardSpec<Float>() is SpringSpec<*>)
                            assertEquals(parent && rotation, settings.cardRotationActive)
                            assertEquals(sidebar, settings.contentInsetSpec<Float>(false, true, sidebar) is SpringSpec<*>)
                            assertEquals(sidebar, settings.contentInsetSpec<Float>(true, false, sidebar) is SpringSpec<*>)
                            assertEquals(!parent, settings.contentInsetSpec<Float>(false, false, sidebar) is SpringSpec<*>)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun legacyCombinedOptionMigratesWithoutChangingEffects() {
        for (legacy in listOf(false, true)) {
            val settings = UiPreferences.getSpringSettings(ReadOnlyPreferences(mapOf(
                "removeExtraSprings" to legacy, "disableNarrowRailSpring" to true)))
            assertEquals(!legacy, settings.inputSpringActive)
            assertEquals(legacy, settings.cardSpringActive)
            assertEquals(legacy, settings.cardRotationActive)
        }
    }

    @Test
    fun explicitChildSettingsOverrideLegacyValue() {
        val settings = UiPreferences.getSpringSettings(ReadOnlyPreferences(mapOf(
            "removeExtraSprings" to true, "disableNarrowRailSpring" to true,
            "inputSpringEnabled" to true, "cardSpringEnabled" to false, "cardRotationEnabled" to false)))
        assertTrue(settings.inputSpringActive)
        assertFalse(settings.cardSpringActive)
        assertFalse(settings.cardRotationActive)
    }
}

private class ReadOnlyPreferences(private val values: Map<String, Any>) : SharedPreferences {
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = values[key] as? Boolean ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = values[key] as? Float ?: defValue
    override fun contains(key: String?): Boolean = values.containsKey(key)
    override fun getAll(): MutableMap<String, *> = values.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? = values[key] as? String ?: defValue
    override fun getInt(key: String?, defValue: Int): Int = values[key] as? Int ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = values[key] as? Long ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = throw UnsupportedOperationException()
    override fun edit(): SharedPreferences.Editor = throw UnsupportedOperationException()
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
}
