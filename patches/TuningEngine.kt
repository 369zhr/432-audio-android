package com.example.audi432

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/**
 * Single source of truth for all theoretical pitch calculations.
 *
 * Historical archives may point to this engine only when their algorithm is
 * explicitly marked executable. The absolute Huangzhong value is an adjustable
 * reference anchor, not a universal historical measurement.
 */
internal data class TuningPitch(
    val name: String,
    val frequencyHz: Double,
    val lawName: String
)

internal data class TuningSnapshot(
    val twelveLus: List<TuningPitch>,
    val pentatonic: List<TuningPitch>,
    val generationOrder: List<TuningPitch>
)

internal enum class PitchSelectionKind { FIVE_TONE, TWELVE_LU }

internal object TuningEngine {
    val luNames = listOf("黄钟", "大吕", "太簇", "夹钟", "姑洗", "仲吕", "蕤宾", "林钟", "夷则", "南吕", "无射", "应钟")
    val fiveToneNames = listOf("宫", "商", "角", "徵", "羽")
    // Pentatonic degrees in the ordered twelve-lü pitch-class cycle.
    // The selected gong rotates this fixed five-note collection through the
    // active law; sanfen intervals therefore retain their non-equal spacing.
    private val pentatonicLyuSteps = listOf(0, 2, 4, 7, 9)
    private val generationToneIndices = listOf(0, 3, 1, 4, 2)
    private val generationLuOrder = listOf("黄钟", "林钟", "太簇", "南吕", "姑洗", "应钟", "蕤宾", "大吕", "夷则", "夹钟", "无射", "仲吕")

    fun ratios(law: LawMode): List<Double> {
        if (law == LawMode.EQUAL) return (0..11).map { 2.0.pow(it / 12.0) }
        fun normalizeOctave(value: Double): Double {
            var result = value
            while (result >= 2.0) result /= 2.0
            while (result < 1.0) result *= 2.0
            return result
        }
        val generated = generationLuOrder.mapIndexed { index, name ->
            name to normalizeOctave(1.5.pow(index.toDouble()))
        }.toMap()
        return luNames.map { generated.getValue(it) }
    }

    fun frequency(config: ToneConfig, luIndex: Int): Double =
        config.huangzhongHz.toDouble() * ratios(config.law)[luIndex.coerceIn(0, 11)]

    private fun octaveRatio(input: Double): Double {
        var value = input
        while (value >= 2.0) value /= 2.0
        while (value < 1.0) value *= 2.0
        return value
    }

    fun nearestLuName(ratio: Double, law: LawMode): String {
        val normalized = octaveRatio(ratio)
        val values = ratios(law)
        val index = values.indices.minByOrNull {
            abs(1200.0 * ln(normalized / values[it]) / ln(2.0))
        } ?: 0
        return luNames[index]
    }

    fun pentatonic(config: ToneConfig): List<TuningPitch> {
        val lawRatios = ratios(config.law)
        val gongIndex = config.gongIndex.coerceIn(0, 11)
        val gongRatio = lawRatios[gongIndex]
        return fiveToneNames.mapIndexed { index, name ->
            val absoluteStep = gongIndex + pentatonicLyuSteps[index]
            val targetIndex = absoluteStep % 12
            val octave = absoluteStep / 12
            // Rotate the five-note collection through the twelve-lü cycle.
            // Crossing the end of the cycle raises the pitch by one octave;
            // this preserves the selected gong as the scale's lower tonic.
            val relativeRatio = lawRatios[targetIndex] * 2.0.pow(octave) / gongRatio
            val hz = config.huangzhongHz.toDouble() * gongRatio * relativeRatio
            TuningPitch(name, hz, nearestLuName(hz / config.huangzhongHz, config.law))
        }
    }

    fun generationOrder(config: ToneConfig): List<TuningPitch> {
        val scale = pentatonic(config)
        return generationToneIndices.map { scale[it] }
    }

    fun snapshot(config: ToneConfig): TuningSnapshot {
        val laws = ratios(config.law).mapIndexed { index, ratio ->
            TuningPitch(luNames[index], config.huangzhongHz * ratio, luNames[index])
        }
        return TuningSnapshot(laws, pentatonic(config), generationOrder(config))
    }

    /**
     * A constant global pitch shifter cannot implement a complete non-equal temperament:
     * each note needs a different correction. This ratio is therefore only the selected
     * note's deviation from its equal-tempered reference, suitable for a calibration probe
     * and explicitly not a full polyphonic temperament renderer.
     */
    fun selectedNoteTemperamentRatio(
        config: ToneConfig,
        kind: PitchSelectionKind,
        index: Int
    ): Double {
        val normalizedIndex = when (kind) {
            PitchSelectionKind.TWELVE_LU -> index.coerceIn(0, 11)
            PitchSelectionKind.FIVE_TONE -> {
                val steps = listOf(0, 2, 4, 7, 9)
                config.gongIndex.coerceIn(0, 11) + steps[index.coerceIn(0, 4)]
            }
        }
        val selected = selectedPitch(config, kind, index)
        val equalTemperedReference = config.huangzhongHz.toDouble() *
            2.0.pow(normalizedIndex / 12.0)
        return selected.frequencyHz / equalTemperedReference
    }

    fun selectedNoteTemperamentRatio(snapshot: ToneSessionSnapshot): Double =
        selectedNoteTemperamentRatio(
            snapshot.config,
            snapshot.pitchSelectionKind,
            if (snapshot.pitchSelectionKind == PitchSelectionKind.FIVE_TONE)
                snapshot.selectedToneIndex else snapshot.selectedLyuIndex
        )

    /**
     * Maps a 440 Hz calibration reference to the currently selected five-tone or
     * twelve-lü pitch. This is a single-target transposition, not polyphonic
     * non-equal-temperament rendering.
     */
    fun selectedPitchToA4Ratio(snapshot: ToneSessionSnapshot): Double =
        selectedPitch(snapshot).frequencyHz / 440.0

    /** Signed pitch distance from the active target; positive means the observed peak is sharp. */
    fun deviationCents(observedHz: Double, targetHz: Double): Double? {
        if (!observedHz.isFinite() || !targetHz.isFinite() || observedHz <= 0.0 || targetHz <= 0.0) return null
        return 1200.0 * ln(observedHz / targetHz) / ln(2.0)
    }

    fun selectedPitch(config: ToneConfig, kind: PitchSelectionKind, index: Int): TuningPitch =
        when (kind) {
            PitchSelectionKind.FIVE_TONE -> pentatonic(config)[index.coerceIn(0, 4)]
            PitchSelectionKind.TWELVE_LU -> snapshot(config).twelveLus[index.coerceIn(0, 11)]
        }

    fun selectedPitch(snapshot: ToneSessionSnapshot): TuningPitch = selectedPitch(
        snapshot.config,
        snapshot.pitchSelectionKind,
        if (snapshot.pitchSelectionKind == PitchSelectionKind.FIVE_TONE) snapshot.selectedToneIndex
        else snapshot.selectedLyuIndex
    )
}
