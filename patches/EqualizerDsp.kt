package com.example.audi432

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class EqFilterType { PEAK, LOW_SHELF, HIGH_SHELF }

data class ParametricEqBand(
    val enabled: Boolean = false,
    val frequencyHz: Float = 1000f,
    val gainDb: Float = 0f,
    val q: Float = 1.0f,
    val type: EqFilterType = EqFilterType.PEAK
)

data class EqSettings(
    val enabled: Boolean = true,
    val preampDb: Float = 0f,
    val graphicDb: List<Float> = List(16) { 0f },
    val parametricBands: List<ParametricEqBand> = listOf(
        ParametricEqBand(frequencyHz = 120f),
        ParametricEqBand(frequencyHz = 500f),
        ParametricEqBand(frequencyHz = 2500f),
        ParametricEqBand(frequencyHz = 8000f)
    )
) {
    fun normalized(): EqSettings = copy(
        preampDb = preampDb.coerceIn(-18f, 12f),
        graphicDb = List(16) { index -> (graphicDb.getOrNull(index) ?: 0f).coerceIn(-12f, 12f) },
        parametricBands = parametricBands.take(18).map {
            it.copy(
                frequencyHz = it.frequencyHz.coerceIn(20f, 20000f),
                gainDb = it.gainDb.coerceIn(-18f, 18f),
                q = it.q.coerceIn(0.25f, 12f)
            )
        }
    )

    companion object {
        val GRAPHIC_FREQUENCIES = listOf(
            25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f,
            1000f, 1600f, 2500f, 4000f, 6300f, 10000f, 16000f, 20000f
        )
        val FLAT = EqSettings()
        val REFERENCE_APK_PROFILE = EqSettings(
            preampDb = -2.5180753f,
            parametricBands = listOf(
                ParametricEqBand(true, 31f, -0.3f, 1.18f),
                ParametricEqBand(true, 63f, 0.4f, 1.18f),
                ParametricEqBand(true, 125f, 0.3f, 1.18f),
                ParametricEqBand(true, 180f, -0.2f, 2.65f),
                ParametricEqBand(true, 250f, -1.2f, 1.18f),
                ParametricEqBand(true, 355f, -0.5f, 2.65f),
                ParametricEqBand(true, 500f, -1.4f, 1.18f),
                ParametricEqBand(true, 710f, -0.5f, 2.65f),
                ParametricEqBand(true, 1000f, 0.6f, 1.18f),
                ParametricEqBand(true, 1400f, 0.9f, 2.65f),
                ParametricEqBand(true, 2000f, 2.1f, 1.18f),
                ParametricEqBand(true, 2800f, 1.3f, 2.65f),
                ParametricEqBand(true, 4000f, -0.2f, 1.18f),
                ParametricEqBand(true, 5600f, -1.6f, 2.65f),
                ParametricEqBand(true, 8000f, -1.1f, 1.18f),
                ParametricEqBand(true, 16000f, 0.1f, 1.18f),
                ParametricEqBand(true, 125f, 1.5f, 0.71f, EqFilterType.LOW_SHELF),
                ParametricEqBand(true, 6700f, 1.5f, 0.71f, EqFilterType.HIGH_SHELF)
            )
        )
    }
}

object AudioDspSettings {
    @Volatile
    var current: EqSettings = EqSettings.FLAT
        private set

    fun update(settings: EqSettings) {
        current = settings.normalized()
    }

    fun load(context: Context): EqSettings {
        val raw = context.getSharedPreferences("audio_dsp_settings", Context.MODE_PRIVATE)
            .getString("settings_v1", null) ?: return EqSettings.FLAT.also(::update)
        return try {
            val root = JSONObject(raw)
            val graphic = root.optJSONArray("graphic")
            val peq = root.optJSONArray("peq")
            val filters = ArrayList<ParametricEqBand>()
            if (peq != null) {
                for (index in 0 until peq.length()) {
                    val item = peq.optJSONObject(index) ?: continue
                    val type = try {
                        EqFilterType.valueOf(item.optString("type", "PEAK"))
                    } catch (_: Throwable) {
                        EqFilterType.PEAK
                    }
                    filters += ParametricEqBand(
                        item.optBoolean("enabled", false),
                        item.optDouble("frequency", 1000.0).toFloat(),
                        item.optDouble("gain", 0.0).toFloat(),
                        item.optDouble("q", 1.0).toFloat(),
                        type
                    )
                }
            }
            EqSettings(
                enabled = root.optBoolean("enabled", true),
                preampDb = root.optDouble("preamp", 0.0).toFloat(),
                graphicDb = List(16) { graphic?.optDouble(it, 0.0)?.toFloat() ?: 0f },
                parametricBands = if (filters.isEmpty()) EqSettings.FLAT.parametricBands else filters
            ).normalized().also(::update)
        } catch (_: Throwable) {
            EqSettings.FLAT.also(::update)
        }
    }

    fun save(context: Context, settings: EqSettings) {
        val value = settings.normalized()
        val root = JSONObject()
            .put("enabled", value.enabled)
            .put("preamp", value.preampDb.toDouble())
        val graphic = JSONArray()
        value.graphicDb.forEach { graphic.put(it.toDouble()) }
        root.put("graphic", graphic)
        val peq = JSONArray()
        value.parametricBands.forEach { band ->
            peq.put(
                JSONObject()
                    .put("enabled", band.enabled)
                    .put("frequency", band.frequencyHz.toDouble())
                    .put("gain", band.gainDb.toDouble())
                    .put("q", band.q.toDouble())
                    .put("type", band.type.name)
            )
        }
        root.put("peq", peq)
        context.getSharedPreferences("audio_dsp_settings", Context.MODE_PRIVATE)
            .edit().putString("settings_v1", root.toString()).apply()
    }
}

/** Stateful, stereo-safe PCM equalizer, applied after SoundTouch in the app-owned PCM path. */
internal class EqualizerDsp(
    private val sampleRate: Int,
    private val channels: Int
) {
    private var activeSettings: EqSettings? = null
    private var filters: List<Biquad> = emptyList()
    private var preamp = 1.0

    init {
        require(sampleRate in 8000..192000)
        require(channels == 1 || channels == 2)
    }

    @Synchronized
    fun process(pcm: ShortArray, settings: EqSettings): ShortArray {
        if (pcm.isEmpty()) return pcm
        val normalized = settings.normalized()
        if (normalized != activeSettings) rebuild(normalized)
        if (!normalized.enabled) return pcm
        for (index in pcm.indices) {
            val channel = index % channels
            var value = pcm[index].toDouble() / 32768.0 * preamp
            for (filter in filters) value = filter.process(value, channel)
            pcm[index] = (value.coerceIn(-1.0, 0.999969) * 32768.0)
                .toInt().coerceIn(-32768, 32767).toShort()
        }
        return pcm
    }

    @Synchronized
    fun reset() {
        filters.forEach { it.clear() }
    }

    private fun rebuild(settings: EqSettings) {
        preamp = 10.0.pow(settings.preampDb / 20.0)
        val built = ArrayList<Biquad>(32)
        settings.graphicDb.forEachIndexed { index, gain ->
            if (kotlin.math.abs(gain) >= 0.01f) {
                createBiquad(EqSettings.GRAPHIC_FREQUENCIES[index], gain, 1.15f, EqFilterType.PEAK)
                    ?.let(built::add)
            }
        }
        settings.parametricBands.forEach { band ->
            if (band.enabled && kotlin.math.abs(band.gainDb) >= 0.01f) {
                createBiquad(band.frequencyHz, band.gainDb, band.q, band.type)?.let(built::add)
            }
        }
        filters = built
        activeSettings = settings
    }

    private fun createBiquad(
        frequency: Float,
        gainDb: Float,
        q: Float,
        type: EqFilterType
    ): Biquad? {
        val f = frequency.toDouble().coerceIn(10.0, sampleRate * 0.475)
        val quality = q.toDouble().coerceIn(0.25, 12.0)
        val amplitude = 10.0.pow(gainDb.coerceIn(-18f, 18f) / 40.0)
        val omega = 2.0 * PI * f / sampleRate
        val c = cos(omega)
        val s = sin(omega)
        val alpha = s / (2.0 * quality)
        val coeff = when (type) {
            EqFilterType.PEAK -> {
                val a0 = 1.0 + alpha / amplitude
                doubleArrayOf(
                    (1.0 + alpha * amplitude) / a0,
                    (-2.0 * c) / a0,
                    (1.0 - alpha * amplitude) / a0,
                    (-2.0 * c) / a0,
                    (1.0 - alpha / amplitude) / a0
                )
            }
            EqFilterType.LOW_SHELF, EqFilterType.HIGH_SHELF -> {
                val slope = 1.0
                val shelfAlpha = s / 2.0 * sqrt((amplitude + 1.0 / amplitude) * (1.0 / slope - 1.0) + 2.0)
                val beta = 2.0 * sqrt(amplitude) * shelfAlpha
                val raw = if (type == EqFilterType.LOW_SHELF) {
                    doubleArrayOf(
                        amplitude * ((amplitude + 1.0) - (amplitude - 1.0) * c + beta),
                        2.0 * amplitude * ((amplitude - 1.0) - (amplitude + 1.0) * c),
                        amplitude * ((amplitude + 1.0) - (amplitude - 1.0) * c - beta),
                        (amplitude + 1.0) + (amplitude - 1.0) * c + beta,
                        -2.0 * ((amplitude - 1.0) + (amplitude + 1.0) * c),
                        (amplitude + 1.0) + (amplitude - 1.0) * c - beta
                    )
                } else {
                    doubleArrayOf(
                        amplitude * ((amplitude + 1.0) + (amplitude - 1.0) * c + beta),
                        -2.0 * amplitude * ((amplitude - 1.0) + (amplitude + 1.0) * c),
                        amplitude * ((amplitude + 1.0) + (amplitude - 1.0) * c - beta),
                        (amplitude + 1.0) - (amplitude - 1.0) * c + beta,
                        2.0 * ((amplitude - 1.0) - (amplitude + 1.0) * c),
                        (amplitude + 1.0) - (amplitude - 1.0) * c - beta
                    )
                }
                val a0 = raw[3]
                doubleArrayOf(raw[0] / a0, raw[1] / a0, raw[2] / a0, raw[4] / a0, raw[5] / a0)
            }
        }
        return Biquad(coeff[0], coeff[1], coeff[2], coeff[3], coeff[4], channels)
    }

    private class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double,
        channelCount: Int
    ) {
        private val z1 = DoubleArray(channelCount)
        private val z2 = DoubleArray(channelCount)

        fun process(input: Double, channel: Int): Double {
            val output = b0 * input + z1[channel]
            z1[channel] = b1 * input - a1 * output + z2[channel]
            z2[channel] = b2 * input - a2 * output
            return output
        }

        fun clear() {
            z1.fill(0.0)
            z2.fill(0.0)
        }
    }
}
