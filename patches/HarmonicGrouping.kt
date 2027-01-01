package com.example.audi432

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/**
 * A mathematical grouping hypothesis over observed spectral peaks.
 * It does not prove that the peaks come from one physical source.
 */
data class HarmonicComponent(
    val frequencyHz: Double,
    val harmonicNumber: Int,
    val deviationCents: Double,
    val relativeMagnitude: Double
)

data class HarmonicGroupEstimate(
    val candidateFundamentalHz: Double,
    val components: List<HarmonicComponent>,
    /** Heuristic evidence score in [0, 1], not a probability. */
    val evidenceScore: Double,
    val toleranceCents: Double
)

/**
 * Conservative harmonic grouping for stationary, approximately harmonic spectra.
 * Bell partials, inharmonic instruments and polyphonic overlaps can violate the model.
 */
object HarmonicGrouping {
    fun estimate(
        peaks: List<SpectralPeak>,
        minFundamentalHz: Double = 40.0,
        maxFundamentalHz: Double = 1_500.0,
        maxHarmonicNumber: Int = 8,
        toleranceCents: Double = 35.0
    ): HarmonicGroupEstimate? {
        if (minFundamentalHz <= 0.0 || maxFundamentalHz <= minFundamentalHz ||
            maxHarmonicNumber < 1 || toleranceCents <= 0.0) return null

        val valid = peaks.filter {
            it.frequencyHz.isFinite() && it.frequencyHz > 0.0 &&
                it.relativeMagnitude.isFinite() && it.relativeMagnitude > 0.0
        }.take(32)
        if (valid.isEmpty()) return null

        val candidates = valid.flatMap { peak ->
            (1..maxHarmonicNumber).map { harmonic -> peak.frequencyHz / harmonic }
        }.filter { it in minFundamentalHz..maxFundamentalHz }.distinct()

        var best: HarmonicGroupEstimate? = null
        for (candidate in candidates) {
            val components = valid.mapNotNull { peak ->
                val options = (1..maxHarmonicNumber).map { h ->
                    val cents = 1200.0 * ln(peak.frequencyHz / (candidate * h)) / ln(2.0)
                    Triple(h, cents, abs(cents))
                }
                val match = options.minByOrNull { it.third } ?: return@mapNotNull null
                if (match.third > toleranceCents) null
                else HarmonicComponent(peak.frequencyHz, match.first, match.second, peak.relativeMagnitude)
            }.distinctBy { it.harmonicNumber }.sortedBy { it.harmonicNumber }

            // One isolated peak cannot establish a harmonic relationship.
            if (components.size < 2 || components.none { it.harmonicNumber == 1 }) continue
            // Lower harmonic numbers carry more direct evidence. This discourages
            // arbitrary subharmonic candidates that merely relabel every other partial.
            val partialEvidence = components.sumOf {
                it.relativeMagnitude / it.harmonicNumber.toDouble().pow(0.65)
            }
            val totalMagnitude = valid.sumOf { it.relativeMagnitude }.coerceAtLeast(1e-12)
            // Reward explaining several observed peaks, while still preferring
            // stronger low-order partials. One loud peak alone should not defeat
            // a coherent multi-partial explanation merely by amplitude.
            val rawScore = components.size.toDouble() + partialEvidence
            val score = (rawScore / (valid.size + totalMagnitude)).coerceIn(0.0, 1.0)
            val estimate = HarmonicGroupEstimate(candidate, components, score, toleranceCents)
            if (best == null ||
                estimate.evidenceScore > best!!.evidenceScore + 1e-9 ||
                (abs(estimate.evidenceScore - best!!.evidenceScore) <= 1e-9 &&
                    estimate.components.size > best!!.components.size)) {
                best = estimate
            }
        }
        return best
    }
}
