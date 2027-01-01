package com.example.audi432

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class EqualizerDspTest {
    @Test fun flatSettingsPreservePcmSamples() {
        val input = ShortArray(4096) { index -> (sin(index * 0.07) * 12000).toInt().toShort() }
        val expected = input.copyOf()
        val output = EqualizerDsp(48000, 1).process(input, EqSettings.FLAT)
        assertTrue(expected.indices.all {
            kotlin.math.abs(expected[it].toInt() - output[it].toInt()) <= 1
        })
    }

    @Test fun sixteenGraphicBandsAreAlwaysPresentAndBounded() {
        val settings = EqSettings(graphicDb = List(16) { if (it == 8) 12f else -12f }).normalized()
        assertEquals(16, settings.graphicDb.size)
        assertEquals(12f, settings.graphicDb[8])
        assertEquals(-12f, settings.graphicDb[0])
    }

    @Test fun referenceApkPresetRetainsAllSixteenPeaksAndTwoShelves() {
        val preset = EqSettings.REFERENCE_APK_PROFILE.normalized()
        assertEquals(18, preset.parametricBands.size)
        assertEquals(EqFilterType.LOW_SHELF, preset.parametricBands[16].type)
        assertEquals(EqFilterType.HIGH_SHELF, preset.parametricBands[17].type)
    }

    @Test fun peakingFilterBoostRaisesEnergyNearItsCenterFrequency() {
        val sampleRate = 48000
        val input = ShortArray(sampleRate) { index ->
            (sin(2.0 * PI * 1000.0 * index / sampleRate) * 5000.0).toInt().toShort()
        }
        val inputRms = rms(input)
        val settings = EqSettings(
            parametricBands = listOf(ParametricEqBand(true, 1000f, 9f, 1.0f))
        )
        val output = EqualizerDsp(sampleRate, 1).process(input, settings)
        assertTrue(rms(output) > inputRms * 1.8)
    }

    @Test fun stereoChannelsKeepIndependentFilterState() {
        val frames = 12000
        val input = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val sample = (sin(2.0 * PI * 1000.0 * i / 48000.0) * 4000.0).toInt().toShort()
            input[i * 2] = sample
            input[i * 2 + 1] = sample
        }
        val settings = EqSettings(graphicDb = List(16) { if (it == 8) 6f else 0f })
        val output = EqualizerDsp(48000, 2).process(input, settings)
        assertEquals(output[output.size - 2], output[output.size - 1])
    }

    private fun rms(pcm: ShortArray): Double =
        sqrt(pcm.map { it.toDouble() * it }.average())
}
