package com.example.audi432

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Describes what the monitor actually measured. A dominant spectral peak is
 * deliberately distinguished from a monophonic fundamental estimate.
 */
enum class AudioAnalysisKind {
    NONE,
    DOMINANT_SPECTRAL_PEAK,
    MONOPHONIC_FUNDAMENTAL
}

data class AudioMonitorSnapshot(
    val running: Boolean = false,
    val inputFrequencyHz: Double? = null,
    val inputConfidence: Double? = null,
    /** Experimental single-source waveform-period estimate, distinct from the strongest FFT peak. */
    val fundamentalFrequencyHz: Double? = null,
    /** 1 - YIN CMNDF at the selected period; not a calibrated probability. */
    val periodicityConfidence: Double? = null,
    val outputFrequencyHz: Double? = null,
    val outputConfidence: Double? = null,
    val spectrum: List<Float> = emptyList(),
    val spectralPeaks: List<SpectralPeak> = emptyList(),
    /** Mathematical harmonic-family hypothesis; not a physical source or note identification. */
    val harmonicGroup: HarmonicGroupEstimate? = null,
    val spectralTracks: List<SpectralTrack> = emptyList(),
    val targetPitchName: String? = null,
    val targetFrequencyHz: Double? = null,
    val deviationCents: Double? = null,
    val analysisKind: AudioAnalysisKind = AudioAnalysisKind.NONE,
    val message: String = "等待用户授权"
)

object AudioMonitorState {
    private val _snapshot = MutableStateFlow(AudioMonitorSnapshot())
    val snapshot = _snapshot.asStateFlow()

    fun update(value: AudioMonitorSnapshot) {
        _snapshot.value = value
    }
}
