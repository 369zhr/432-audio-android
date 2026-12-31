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
    private val sanfenScaleRatios = listOf(1.0, 9.0 / 8.0, 81.0 / 64.0, 3.0 / 2.0, 27.0 / 16.0)
    private val generationRatios = listOf(1.0, 3.0 / 2.0, 9.0 / 8.0, 27.0 / 16.0, 81.0 / 64.0)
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
        val ratios = ratios(config.law)
        val gongRatio = ratios[config.gongIndex.coerceIn(0, 11)]
        val equalSteps = listOf(0, 2, 4, 7, 9)
        return fiveToneNames.mapIndexed { index, name ->
            val interval = if (config.law == LawMode.EQUAL) {
                2.0.pow(equalSteps[index] / 12.0)
            } else sanfenScaleRatios[index]
            val hz = config.huangzhongHz * octaveRatio(gongRatio * interval)
            TuningPitch(name, hz.toDouble(), nearestLuName(hz / config.huangzhongHz, config.law))
        }
    }

    fun generationOrder(config: ToneConfig): List<TuningPitch> {
        val gongRatio = ratios(config.law)[config.gongIndex.coerceIn(0, 11)]
        val names = listOf("宫", "徵", "商", "羽", "角")
        val equalSteps = listOf(0, 7, 2, 9, 4)
        return names.mapIndexed { index, name ->
            val interval = if (config.law == LawMode.EQUAL) {
                2.0.pow(equalSteps[index] / 12.0)
            } else generationRatios[index]
            TuningPitch(name, config.huangzhongHz * octaveRatio(gongRatio * interval), "")
        }
    }

    fun snapshot(config: ToneConfig): TuningSnapshot {
        val laws = ratios(config.law).mapIndexed { index, ratio ->
            TuningPitch(luNames[index], config.huangzhongHz * ratio, luNames[index])
        }
        return TuningSnapshot(laws, pentatonic(config), generationOrder(config))
    }

    fun selectedPitch(config: ToneConfig, kind: PitchSelectionKind, index: Int): TuningPitch =
        when (kind) {
            PitchSelectionKind.FIVE_TONE -> pentatonic(config)[index.coerceIn(0, 4)]
            PitchSelectionKind.TWELVE_LU -> snapshot(config).twelveLus[index.coerceIn(0, 11)]
        }
}
