package com.example.audi432

import kotlin.math.abs
import kotlin.math.ln

/** A short-lived identity for one spectral component across adjacent analysis frames. */
data class SpectralTrack(
    val id: Int,
    val frequencyHz: Double,
    val magnitude: Double,
    val relativeMagnitude: Double,
    val ageFrames: Int,
    val missedFrames: Int = 0,
    /** Smoothed frequency movement in Hz per analysis frame; not a physical source identity. */
    val frequencyVelocityHzPerFrame: Double = 0.0,
    /** Last measured frequency, kept separate from the smoothed display frequency. */
    val lastObservedFrequencyHz: Double = frequencyHz
)

/**
 * Predictive nearest-frequency tracker. It smooths small frame-to-frame movement and
 * briefly retains a component through gaps. Velocity prediction helps during crossings,
 * but cannot prove physical source identity. It does not classify notes, harmonics,
 * bell modes, or independent sound sources.
 *
 * One instance belongs to one audio-capture session; do not share across threads.
 */
class SpectralPeakTracker(
    private val maxTracks: Int = 8,
    private val maxDistanceCents: Double = 65.0,
    private val maxMissedFrames: Int = 2
) {
    private var nextId = 1
    private var current = emptyList<SpectralTrack>()

    fun update(peaks: List<SpectralPeak>): List<SpectralTrack> {
        val valid = peaks.filter {
            it.frequencyHz.isFinite() && it.frequencyHz > 0.0 &&
                it.magnitude.isFinite() && it.magnitude >= 0.0 &&
                it.relativeMagnitude.isFinite()
        }.take(maxTracks)

        data class Candidate(val trackIndex: Int, val peakIndex: Int, val distanceCents: Double)
        val candidates = buildList {
            current.forEachIndexed { ti, track ->
                val predictedHz = (track.lastObservedFrequencyHz + track.frequencyVelocityHzPerFrame * (track.missedFrames + 1)).coerceAtLeast(0.001)
                valid.forEachIndexed { pi, peak ->
                    val cents = abs(1200.0 * ln(peak.frequencyHz / predictedHz) / ln(2.0))
                    if (cents <= maxDistanceCents) add(Candidate(ti, pi, cents))
                }
            }
        }.sortedBy { it.distanceCents }

        val matchedTracks = mutableSetOf<Int>()
        val matchedPeaks = mutableSetOf<Int>()
        val next = mutableListOf<SpectralTrack>()
        for (candidate in candidates) {
            if (candidate.trackIndex in matchedTracks || candidate.peakIndex in matchedPeaks) continue
            matchedTracks.add(candidate.trackIndex)
            matchedPeaks.add(candidate.peakIndex)
            val old = current[candidate.trackIndex]
            val peak = valid[candidate.peakIndex]
            val elapsedFrames = old.missedFrames + 1
            val observedVelocity = (peak.frequencyHz - old.lastObservedFrequencyHz) / elapsedFrames
            val predictedHz = old.lastObservedFrequencyHz + old.frequencyVelocityHzPerFrame * elapsedFrames
            next += SpectralTrack(
                id = old.id,
                frequencyHz = predictedHz * 0.65 + peak.frequencyHz * 0.35,
                magnitude = old.magnitude * 0.5 + peak.magnitude * 0.5,
                relativeMagnitude = old.relativeMagnitude * 0.5 + peak.relativeMagnitude * 0.5,
                ageFrames = old.ageFrames + 1,
                missedFrames = 0,
                frequencyVelocityHzPerFrame = observedVelocity,
                lastObservedFrequencyHz = peak.frequencyHz
            )
        }

        current.forEachIndexed { index, old ->
            if (index !in matchedTracks && old.missedFrames < maxMissedFrames) {
                next += old.copy(
                    magnitude = old.magnitude * 0.65,
                    relativeMagnitude = old.relativeMagnitude * 0.65,
                    missedFrames = old.missedFrames + 1
                )
            }
        }
        valid.forEachIndexed { index, peak ->
            if (index !in matchedPeaks) {
                next += SpectralTrack(nextId++, peak.frequencyHz, peak.magnitude,
                    peak.relativeMagnitude, ageFrames = 1)
            }
        }
        current = next.sortedByDescending { it.magnitude }.take(maxTracks)
        return current
    }

    fun reset() {
        current = emptyList()
        nextId = 1
    }
}
