package com.example.audi432

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class FrequencyAnalyzerTest {
    private fun sine(frequencyHz: Double, sampleRate: Int = 48_000, size: Int = 4096): ShortArray =
        ShortArray(size) { index ->
            (sin(2.0 * PI * frequencyHz * index / sampleRate) * 12_000.0).toInt().toShort()
        }

    @Test fun zeroPaddedFftMeasuresReferenceFrequenciesWithinTwentyMillihertz() {
        listOf(87.0, 88.0, 256.0, 369.0, 417.0, 432.0, 440.0, 528.0, 639.0, 963.0).forEach { expected ->
            val reading = FrequencyAnalyzer.dominantFrequency(sine(expected), 48_000)
            assertNotNull("No reading for $expected Hz", reading)
            assertEquals("Frequency error at $expected Hz", expected, reading!!.dominantFrequencyHz, 0.02)
        }
    }

    @Test fun analyzerKeepsSpectrumAndConfidenceInValidRanges() {
        val reading = FrequencyAnalyzer.dominantFrequency(sine(432.0), 48_000)!!
        assertEquals(72, reading.spectrum.size)
        assertTrue(reading.confidence in 0.0..1.0)
        assertTrue(reading.spectrum.all { it in 0f..1f })
    }

    @Test fun nonBinAlignedToneAndDcOffsetAreMeasuredCorrectly() {
        val sampleRate = 48_000
        val samples = ShortArray(4096) { index ->
            (4_000.0 + sin(2.0 * PI * 437.37 * index / sampleRate) * 9_000.0)
                .toInt().toShort()
        }
        val reading = FrequencyAnalyzer.dominantFrequency(samples, sampleRate)
        assertNotNull(reading)
        assertEquals(437.37, reading!!.dominantFrequencyHz, 0.05)
    }

    @Test fun dominantPeakDoesNotPretendToBeTheFundamentalInPolyphonicAudio() {
        val sampleRate = 48_000
        val samples = ShortArray(4096) { index ->
            val t = index.toDouble() / sampleRate
            val weakLowTone = sin(2.0 * PI * 220.0 * t) * 2_500.0
            val strongHighTone = sin(2.0 * PI * 440.0 * t) * 10_000.0
            (weakLowTone + strongHighTone).toInt().toShort()
        }
        val reading = FrequencyAnalyzer.dominantFrequency(samples, sampleRate)
        assertNotNull(reading)
        // The API intentionally reports the strongest component. It does not
        // claim to infer the perceptual/root fundamental of a mixture.
        assertEquals(440.0, reading!!.dominantFrequencyHz, 0.05)
    }

    @Test fun analyzerExposesMultipleSpectralComponentsWithoutCallingThemNotes() {
        val sampleRate = 48_000
        val samples = ShortArray(4096) { index ->
            val t = index.toDouble() / sampleRate
            val toneA = sin(2.0 * PI * 220.0 * t) * 8_000.0
            val toneB = sin(2.0 * PI * 329.63 * t) * 6_000.0
            (toneA + toneB).toInt().toShort()
        }
        val reading = FrequencyAnalyzer.dominantFrequency(samples, sampleRate)
        assertNotNull(reading)
        val peaks = reading!!.spectralPeaks
        assertTrue("Expected at least two spectral components", peaks.size >= 2)
        assertTrue(
            "Expected a component near 220 Hz",
            peaks.any { kotlin.math.abs(it.frequencyHz - 220.0) < 1.0 }
        )
        assertTrue(
            "Expected a component near 329.63 Hz",
            peaks.any { kotlin.math.abs(it.frequencyHz - 329.63) < 1.0 }
        )
        assertTrue(peaks.all { it.relativeMagnitude in 0.0..1.0 })
    }

    @Test fun strongSecondHarmonicCanOutrankAWeakFundamental() {
        val sampleRate = 48_000
        val samples = ShortArray(4096) { index ->
            val t = index.toDouble() / sampleRate
            val fundamental = sin(2.0 * PI * 220.0 * t) * 2_000.0
            val secondHarmonic = sin(2.0 * PI * 440.0 * t) * 11_000.0
            (fundamental + secondHarmonic).toInt().toShort()
        }
        val reading = FrequencyAnalyzer.dominantFrequency(samples, sampleRate)
        assertNotNull(reading)
        assertEquals(440.0, reading!!.dominantFrequencyHz, 0.05)
    }

    @Test fun yinEstimatorFindsWeakFundamentalBelowStrongerSecondHarmonic() {
        val sampleRate = 48_000
        val samples = ShortArray(4096) { index ->
            val t = index.toDouble() / sampleRate
            val weakFundamental = sin(2.0 * PI * 220.0 * t) * 2_500.0
            val strongSecondHarmonic = sin(2.0 * PI * 440.0 * t) * 10_000.0
            (weakFundamental + strongSecondHarmonic).toInt().toShort()
        }
        val reading = FrequencyAnalyzer.estimateMonophonicFundamental(samples, sampleRate)
        assertNotNull("YIN should recover the 220 Hz waveform period", reading)
        assertEquals(220.0, reading!!, 1.0)
    }

    @Test fun yinEstimateExposesPeriodicityScoreSeparatelyFromFrequency() {
        val estimate = FrequencyAnalyzer.estimateMonophonicFundamentalWithConfidence(
            sine(440.0), 48_000
        )
        assertNotNull(estimate)
        assertEquals(440.0, estimate!!.frequencyHz, 1.0)
        assertTrue(estimate.periodicityConfidence in 0.0..1.0)
        assertTrue("A clean periodic tone should have a strong periodicity score",
            estimate.periodicityConfidence > 0.8)
    }

    @Test fun yinEstimatorKeepsPureToneAtItsActualFundamental() {
        val reading = FrequencyAnalyzer.estimateMonophonicFundamental(sine(440.0), 48_000)
        assertNotNull(reading)
        assertEquals(440.0, reading!!, 1.0)
    }

    @Test fun yinEstimatorRejectsSilence() {
        assertNull(FrequencyAnalyzer.estimateMonophonicFundamental(ShortArray(4096), 48_000))
    }

    @Test fun silenceDoesNotProduceAFakeFrequency() {
        assertNull(FrequencyAnalyzer.dominantFrequency(ShortArray(4096), 48_000))
    }
    @Test fun yinEstimatorTracksNonBinAlignedPitchesAcrossSampleRates() {
        val cases = listOf(
            Triple(113.7, 48_000, 4096),
            Triple(997.3, 44_100, 4096),
            Triple(261.63, 44_100, 4096)
        )
        cases.forEach { (expected, sampleRate, size) ->
            val reading = FrequencyAnalyzer.estimateMonophonicFundamental(
                sine(expected, sampleRate, size), sampleRate
            )
            assertNotNull("YIN should detect $expected Hz at $sampleRate Hz", reading)
            assertEquals(expected, reading!!, 1.5)
        }
    }


    @Test fun spectralTrackerKeepsIdentityAcrossSmallFrequencyMovement() {
        val tracker = SpectralPeakTracker()
        val first = tracker.update(listOf(
            SpectralPeak(220.0, 100.0, 1.0),
            SpectralPeak(330.0, 60.0, 0.6)
        ))
        val second = tracker.update(listOf(
            SpectralPeak(221.0, 80.0, 1.0),
            SpectralPeak(329.0, 50.0, 0.62)
        ))
        assertEquals(2, second.size)
        assertEquals(first[0].id, second[0].id)
        assertEquals(first[1].id, second[1].id)
        assertTrue(second.all { it.ageFrames == 2 && it.missedFrames == 0 })
        assertEquals(220.35, second.first { it.id == first[0].id }.frequencyHz, 0.001)
    }

    @Test fun spectralTrackerRetainsBriefDropoutThenExpiresTrack() {
        val tracker = SpectralPeakTracker(maxMissedFrames = 2)
        val initial = tracker.update(listOf(SpectralPeak(440.0, 100.0, 1.0))).single()
        val dropout = tracker.update(emptyList()).single()
        assertEquals(initial.id, dropout.id)
        assertEquals(1, dropout.missedFrames)
        tracker.update(emptyList())
        assertTrue(tracker.update(emptyList()).isEmpty())
    }

    @Test fun spectralTrackerSeparatesNearbyComponentsAndStartsNewIdentityAfterLargeJump() {
        val tracker = SpectralPeakTracker(maxDistanceCents = 50.0)
        val first = tracker.update(listOf(
            SpectralPeak(220.0, 100.0, 1.0),
            SpectralPeak(330.0, 80.0, 0.8)
        ))
        val next = tracker.update(listOf(
            SpectralPeak(220.5, 95.0, 1.0),
            SpectralPeak(331.0, 75.0, 0.8)
        ))
        assertEquals(first.map { it.id }.toSet(), next.map { it.id }.toSet())
        val changed = tracker.update(listOf(SpectralPeak(880.0, 90.0, 1.0)))
        assertTrue(changed.any { it.id !in first.map { old -> old.id } })
    }


    @Test fun spectralTrackerUsesFrequencyTrendToPreserveTracksAcrossCrossing() {
        val tracker = SpectralPeakTracker(maxDistanceCents = 500.0)
        val first = tracker.update(listOf(
            SpectralPeak(200.0, 100.0, 1.0),
            SpectralPeak(250.0, 90.0, 0.9)
        ))
        val risingId = first.minBy { it.frequencyHz }.id
        val fallingId = first.maxBy { it.frequencyHz }.id

        tracker.update(listOf(
            SpectralPeak(210.0, 100.0, 1.0),
            SpectralPeak(230.0, 90.0, 0.9)
        ))
        val crossed = tracker.update(listOf(
            SpectralPeak(225.0, 100.0, 1.0),
            SpectralPeak(195.0, 90.0, 0.9)
        ))

        assertTrue("Rising track should follow the rising frequency", crossed
            .single { it.id == risingId }.lastObservedFrequencyHz > 210.0)
        assertTrue("Falling track should follow the falling frequency", crossed
            .single { it.id == fallingId }.lastObservedFrequencyHz < 230.0)
    }
}
