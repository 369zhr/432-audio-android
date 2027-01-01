package com.example.audi432

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HarmonicGroupingTest {
    @Test fun groupsApproximateIntegerRelatedPartialsAroundFundamental() {
        val result = HarmonicGrouping.estimate(listOf(
            SpectralPeak(220.0, 1.0, 0.25),
            SpectralPeak(440.4, 0.8, 0.20),
            SpectralPeak(660.2, 0.5, 0.12),
            SpectralPeak(329.63, 0.7, 0.18)
        ))
        assertNotNull(result)
        assertEquals(220.0, result!!.candidateFundamentalHz, 0.2)
        assertEquals(listOf(1, 2, 3), result.components.map { it.harmonicNumber })
        assertTrue(result.evidenceScore in 0.0..1.0)
        // The unrelated 329.63 Hz component must not be forced into this group.
        assertTrue(result.components.none { kotlin.math.abs(it.frequencyHz - 329.63) < 1.0 })
    }

    @Test fun doesNotInventAnUnobservedSubharmonicRootToAbsorbAnUnrelatedPeak() {
        val result = HarmonicGrouping.estimate(listOf(
            SpectralPeak(220.0, 1.0, 0.25),
            SpectralPeak(440.4, 0.8, 0.20),
            SpectralPeak(660.2, 0.5, 0.12),
            SpectralPeak(329.63, 0.7, 0.18)
        ))
        assertNotNull(result)
        assertEquals(220.0, result!!.candidateFundamentalHz, 0.2)
        assertTrue(result.components.none { kotlin.math.abs(it.frequencyHz - 329.63) < 1.0 })
    }

    @Test fun strongestSecondHarmonicDoesNotAutomaticallyBecomeCandidateRoot() {
        val result = HarmonicGrouping.estimate(listOf(
            SpectralPeak(220.0, 0.2, 0.2),
            SpectralPeak(440.0, 1.0, 1.0)
        ))
        assertNotNull(result)
        assertEquals(220.0, result!!.candidateFundamentalHz, 0.1)
    }

    @Test fun rejectsInvalidOrEmptyInput() {
        assertNull(HarmonicGrouping.estimate(emptyList()))
        assertNull(HarmonicGrouping.estimate(listOf(SpectralPeak(Double.NaN, 1.0, 1.0))))
    }

    @Test fun aSinglePeakCannotEstablishAHarmonicFamily() {
        assertNull(HarmonicGrouping.estimate(listOf(SpectralPeak(440.0, 1.0, 1.0))))
    }

    @Test fun unrelatedInharmonicPeaksDoNotFormAHarmonicFamily() {
        val result = HarmonicGrouping.estimate(listOf(
            SpectralPeak(200.0, 1.0, 1.0),
            SpectralPeak(317.0, 0.7, 0.7)
        ), toleranceCents = 20.0)
        assertNull(result)
    }
}
