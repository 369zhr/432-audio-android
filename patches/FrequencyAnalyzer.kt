package com.example.audi432

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * confidence is a peak-concentration score within the configured analysis band,
 * not a calibrated probability that the reported frequency is the signal's
 * fundamental. A strong harmonic or one component of a polyphonic signal can
 * legitimately receive a high score.
 */
data class SpectralPeak(
    val frequencyHz: Double,
    val magnitude: Double,
    /** Relative to the strongest detected peak; not a note or harmonic classification. */
    val relativeMagnitude: Double
)

data class FundamentalEstimate(
    val frequencyHz: Double,
    /** 1 - selected YIN CMNDF value; a periodicity score, not a probability. */
    val periodicityConfidence: Double
)

data class FrequencyReading(
    val dominantFrequencyHz: Double,
    val peakMagnitude: Double,
    val confidence: Double,
    val spectrum: List<Float>,
    /** Strong local spectral components. Harmonics and independent notes are not yet separated. */
    val spectralPeaks: List<SpectralPeak> = emptyList(),
    /** Experimental single-source waveform-period estimate; null when not reliable. */
    val fundamentalEstimate: FundamentalEstimate? = null
)

/**
 * Zero-padded radix-2 FFT analyser.
 * Reports the strongest spectral peak, not necessarily a polyphonic signal's perceived fundamental.
 */
object FrequencyAnalyzer {
    private const val ZERO_PADDING_FACTOR = 4

    fun dominantFrequency(
        pcm: ShortArray,
        sampleRate: Int,
        minHz: Double = 35.0,
        maxHz: Double = 4000.0
    ): FrequencyReading? {
        val windowSize = Integer.highestOneBit(pcm.size)
        if (windowSize < 1024 || sampleRate <= 0 || minHz <= 0.0 || maxHz <= minHz) return null

        val fftSize = windowSize * ZERO_PADDING_FACTOR
        val real = DoubleArray(fftSize)
        val imag = DoubleArray(fftSize)

        var mean = 0.0
        for (i in 0 until windowSize) mean += pcm[i].toDouble()
        mean /= windowSize

        // Apply the Hann window to the real samples; the remaining FFT input is zero padding.
        for (i in 0 until windowSize) {
            val hann = 0.5 * (1.0 - cos(2.0 * PI * i / (windowSize - 1)))
            real[i] = (pcm[i].toDouble() - mean) * hann
        }

        fft(real, imag)
        val binHz = sampleRate.toDouble() / fftSize
        val first = maxOf(1, (minHz / binHz).toInt())
        val last = minOf(fftSize / 2 - 1, (minOf(maxHz, sampleRate / 2.0) / binHz).toInt())
        if (last <= first) return null

        var peakBin = first
        var peakPower = 0.0
        var totalPower = 0.0
        for (k in first..last) {
            val power = real[k] * real[k] + imag[k] * imag[k]
            totalPower += power
            if (power > peakPower) {
                peakPower = power
                peakBin = k
            }
        }
        if (peakPower <= 1e-12) return null

        // Four-times zero padding reduces the interpolation bias that caused 432 Hz
        // to be reported as approximately 431.88 Hz with the old 4096-point FFT.
        fun logPower(k: Int): Double {
            val power = real[k] * real[k] + imag[k] * imag[k]
            return ln(maxOf(power, 1e-20))
        }
        val left = logPower(peakBin - 1)
        val center = logPower(peakBin)
        val right = logPower(peakBin + 1)
        val denominator = left - 2.0 * center + right
        val offset = if (kotlin.math.abs(denominator) > 1e-12) {
            (0.5 * (left - right) / denominator).coerceIn(-1.0, 1.0)
        } else 0.0
        val frequency = (peakBin + offset) * binHz

        // Preserve several strong local spectral components for future partial tracking.
        // They are intentionally called peaks, not notes: harmonics can appear here too.
        val candidateBins = (maxOf(first + 1, 2)..minOf(last - 1, fftSize / 2 - 2))
            .filter { k ->
                val power = real[k] * real[k] + imag[k] * imag[k]
                val before = real[k - 1] * real[k - 1] + imag[k - 1] * imag[k - 1]
                val after = real[k + 1] * real[k + 1] + imag[k + 1] * imag[k + 1]
                power >= before && power > after && power >= peakPower * 0.025
            }
            .sortedByDescending { k -> real[k] * real[k] + imag[k] * imag[k] }
        val selectedBins = mutableListOf<Int>()
        for (candidate in candidateBins) {
            if (selectedBins.none { kotlin.math.abs(it - candidate) < 3 }) {
                selectedBins += candidate
                if (selectedBins.size == 8) break
            }
        }
        val spectralPeaks = selectedBins.map { k ->
            val leftPower = real[k - 1] * real[k - 1] + imag[k - 1] * imag[k - 1]
            val centerPower = real[k] * real[k] + imag[k] * imag[k]
            val rightPower = real[k + 1] * real[k + 1] + imag[k + 1] * imag[k + 1]
            val l = ln(maxOf(leftPower, 1e-20))
            val m = ln(maxOf(centerPower, 1e-20))
            val r = ln(maxOf(rightPower, 1e-20))
            val curvature = l - 2.0 * m + r
            val subBin = if (kotlin.math.abs(curvature) > 1e-12) {
                (0.5 * (l - r) / curvature).coerceIn(-1.0, 1.0)
            } else 0.0
            val magnitude = sqrt(centerPower)
            SpectralPeak(
                frequencyHz = (k + subBin) * binHz,
                magnitude = magnitude,
                relativeMagnitude = (magnitude / sqrt(peakPower)).coerceIn(0.0, 1.0)
            )
        }

        // This is a relative peak-concentration score, not a probability.
        // Zero padding increases the number of bins; compensate so the score
        // remains roughly comparable to the original unpadded spectrum.
        val confidence = (peakPower / maxOf(totalPower, 1e-12) * ZERO_PADDING_FACTOR)
            .coerceIn(0.0, 1.0)

        val bands = 72
        val lowLog = ln(35.0)
        val highLog = ln(minOf(8_000.0, sampleRate / 2.0))
        val raw = FloatArray(bands)
        var displayMax = 1e-12
        for (i in 0 until bands) {
            val f0 = kotlin.math.exp(lowLog + (highLog - lowLog) * i / bands)
            val f1 = kotlin.math.exp(lowLog + (highLog - lowLog) * (i + 1) / bands)
            val k0 = maxOf(1, (f0 / binHz).toInt())
            val k1 = minOf(fftSize / 2 - 1, maxOf(k0, (f1 / binHz).toInt()))
            var bandPower = 0.0
            for (k in k0..k1) {
                bandPower = maxOf(bandPower, real[k] * real[k] + imag[k] * imag[k])
            }
            raw[i] = bandPower.toFloat()
            displayMax = maxOf(displayMax, bandPower)
        }
        val spectrum = raw.map { value ->
            sqrt((value / displayMax).toDouble()).toFloat().coerceIn(0f, 1f)
        }
        return FrequencyReading(frequency, sqrt(peakPower), confidence, spectrum, spectralPeaks)
    }

    /**
     * Experimental monophonic fundamental estimator based on the YIN difference function.
     *
     * Unlike dominantFrequency(), this looks for waveform periodicity and can therefore
     * recover a weak fundamental when its second harmonic is stronger. It is intended
     * for one pitched source at a time; polyphonic mixtures and two-tone bells require
     * a multi-pitch / partial-tracking model and must not be interpreted as one note.
     *
     * Returns null for silence, weak/noisy signals without a clear periodicity minimum,
     * or inputs too short for the requested frequency range.
     */
    fun estimateMonophonicFundamental(
        pcm: ShortArray,
        sampleRate: Int,
        minHz: Double = 55.0,
        maxHz: Double = 1200.0,
        threshold: Double = 0.18
    ): Double? = estimateMonophonicFundamentalWithConfidence(pcm, sampleRate, minHz, maxHz, threshold)?.frequencyHz

    fun estimateMonophonicFundamentalWithConfidence(
        pcm: ShortArray,
        sampleRate: Int,
        minHz: Double = 55.0,
        maxHz: Double = 1200.0,
        threshold: Double = 0.18
    ): FundamentalEstimate? {
        if (sampleRate <= 0 || minHz <= 0.0 || maxHz <= minHz ||
            threshold <= 0.0 || threshold >= 1.0 || pcm.size < 1024) return null

        val size = Integer.highestOneBit(pcm.size)
        val signal = DoubleArray(size)
        var mean = 0.0
        for (i in 0 until size) mean += pcm[i].toDouble()
        mean /= size
        var energy = 0.0
        for (i in 0 until size) {
            signal[i] = pcm[i].toDouble() - mean
            energy += signal[i] * signal[i]
        }
        if (energy / size < 25.0) return null

        val minTau = maxOf(2, (sampleRate / maxHz).toInt())
        val maxTau = minOf(size / 2, (sampleRate / minHz).toInt())
        if (maxTau <= minTau + 2) return null

        val difference = DoubleArray(maxTau + 1)
        for (tau in 1..maxTau) {
            var sum = 0.0
            val limit = size - tau
            for (i in 0 until limit) {
                val delta = signal[i] - signal[i + tau]
                sum += delta * delta
            }
            difference[tau] = sum
        }

        // Cumulative mean normalized difference function (YIN CMNDF).
        val normalized = DoubleArray(maxTau + 1)
        var running = 0.0
        normalized[0] = 1.0
        for (tau in 1..maxTau) {
            running += difference[tau]
            normalized[tau] = if (running > 1e-20) difference[tau] * tau / running else 1.0
        }

        // Start with the first clear periodicity minimum. Selecting the globally
        // deepest trough is unsafe: a pure tone also repeats at 2x, 3x and 4x its
        // period, and finite windows can make those longer-lag troughs look deeper.
        var selectedTau = -1
        for (candidate in minTau..maxTau) {
            val isLocalMinimum = candidate == maxTau ||
                normalized[candidate] <= normalized[candidate + 1]
            if (isLocalMinimum && normalized[candidate] < threshold) {
                selectedTau = candidate
                break
            }
        }
        if (selectedTau < 0) return null

        // A strong second harmonic can create a half-period candidate whose
        // periodicity is only moderately clear. In that case, check specifically
        // for a much clearer full-period trough near 2x the lag. Do not keep
        // searching for arbitrary deeper multiples: that causes subharmonic errors.
        if (normalized[selectedTau] > 0.02) {
            val doubled = selectedTau * 2
            val radius = maxOf(2, (selectedTau * 0.03).toInt())
            val from = maxOf(minTau, doubled - radius)
            val to = minOf(maxTau, doubled + radius)
            var fullPeriodTau = -1
            var fullPeriodValue = 0.02
            for (candidate in from..to) {
                val isLocalMinimum =
                    (candidate == from || normalized[candidate] <= normalized[candidate - 1]) &&
                    (candidate == to || normalized[candidate] <= normalized[candidate + 1])
                if (isLocalMinimum && normalized[candidate] < fullPeriodValue) {
                    fullPeriodTau = candidate
                    fullPeriodValue = normalized[candidate]
                }
            }
            if (fullPeriodTau >= 0) selectedTau = fullPeriodTau
        }

        val left = normalized[maxOf(minTau, selectedTau - 1)]
        val center = normalized[selectedTau]
        val right = normalized[minOf(maxTau, selectedTau + 1)]
        val denominator = left - 2.0 * center + right
        val offset = if (kotlin.math.abs(denominator) > 1e-12) {
            (0.5 * (left - right) / denominator).coerceIn(-1.0, 1.0)
        } else 0.0
        val refinedTau = selectedTau + offset
        if (refinedTau <= 0.0) return null
        val refinedFrequency = sampleRate.toDouble() / refinedTau
        val periodicityConfidence = (1.0 - center).coerceIn(0.0, 1.0)
        return FundamentalEstimate(refinedFrequency, periodicityConfidence)
    }

    private fun fft(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wLenR = cos(angle)
            val wLenI = sin(angle)
            var start = 0
            while (start < n) {
                var wr = 1.0
                var wi = 0.0
                for (i in 0 until len / 2) {
                    val even = start + i
                    val odd = even + len / 2
                    val tr = real[odd] * wr - imag[odd] * wi
                    val ti = real[odd] * wi + imag[odd] * wr
                    real[odd] = real[even] - tr
                    imag[odd] = imag[even] - ti
                    real[even] += tr
                    imag[even] += ti
                    val nextWr = wr * wLenR - wi * wLenI
                    wi = wr * wLenI + wi * wLenR
                    wr = nextWr
                }
                start += len
            }
            len = len shl 1
        }
    }
}
