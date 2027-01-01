package com.example.audi432

import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build

/**
 * Best-effort device output EQ using Android's legacy session-0 attachment.
 * Successful creation/control is reported separately from proven global routing.
 */
object GlobalOutputEqualizer {
    private var effect: DynamicsProcessing? = null
    private var legacyEffect: Equalizer? = null
    @Volatile var isEnabled: Boolean = false
        private set

    @Synchronized
    fun enable(settings: EqSettings): String {
        if (Build.VERSION.SDK_INT < 28) return "系统版本不支持 DynamicsProcessing"
        disable()
        val normalized = settings.normalized()
        if (!normalized.enabled) return "均衡器总开关已关闭；未启用设备级 EQ。"
        var primary: DynamicsProcessing? = null
        return try {
            val channel = DynamicsProcessing.Channel(
                normalized.preampDb, true, 16, false, 0, false, 0, false
            )
            val cutoffs = floatArrayOf(
                40f, 63f, 100f, 160f, 250f, 400f, 630f, 1000f,
                1600f, 2500f, 4000f, 6300f, 8000f, 10000f, 16000f, 20000f
            )
            for (index in 0 until 16) {
                channel.setPreEqBand(
                    index,
                    DynamicsProcessing.EqBand(true, cutoffs[index], normalized.graphicDb[index])
                )
            }
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2, true, 16, false, 0, false, 0, false
            ).setAllChannelsTo(channel).build()

            val created = DynamicsProcessing(0, 0, config)
            primary = created
            if (!created.hasControl()) {
                created.release()
                primary = null
                return "Session 0 效果实例已创建，但没有参数控制权；未启用。"
            }
            val result = created.setEnabled(true)
            if (result != AudioEffect.SUCCESS || !created.enabled) {
                created.release()
                return "Session 0 效果启用失败，系统返回码：" + result
            }
            effect = created
            primary = null
            isEnabled = true
            "Session 0 DynamicsProcessing 已创建并启用，16 段控制权已取得。系统是否将其应用到全部扬声器/耳机输出，仍需真机回采验证。"
        } catch (primaryError: Throwable) {
            try { primary?.setEnabled(false) } catch (_: Throwable) { }
            try { primary?.release() } catch (_: Throwable) { }
            primary = null
            // Some vendor audio HALs expose the effect descriptor but cannot
            // initialize the DynamicsProcessing engine. Try the legacy system EQ
            // as a reduced-capability fallback instead of silently giving up.
            var legacy: Equalizer? = null
            try {
                legacy = Equalizer(0, 0)
                if (!legacy.hasControl()) {
                    throw IllegalStateException("传统 Equalizer 没有参数控制权")
                }
                val range = legacy.bandLevelRange
                val bandCount = legacy.numberOfBands.toInt()
                if (bandCount <= 0 || range.size < 2) {
                    throw IllegalStateException("系统未提供可用 EQ 频段")
                }
                var verifiedBands = 0
                for (band in 0 until bandCount) {
                    val centerHz = legacy.getCenterFreq(band.toShort()).toDouble() / 1000.0
                    val nearest = EqSettings.GRAPHIC_FREQUENCIES.indices.minByOrNull {
                        kotlin.math.abs(EqSettings.GRAPHIC_FREQUENCIES[it] - centerHz)
                    } ?: 0
                    val requestedMb = (normalized.graphicDb[nearest] * 100f).toInt()
                    val level = requestedMb.coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                    legacy.setBandLevel(band.toShort(), level)
                    val readBack = legacy.getBandLevel(band.toShort())
                    if (kotlin.math.abs(readBack.toInt() - level.toInt()) > 1) {
                        throw IllegalStateException(
                            "第 ${band + 1} 段参数回读不一致：写入 ${level} mB，读回 ${readBack} mB"
                        )
                    }
                    verifiedBands++
                }
                val result = legacy.setEnabled(true)
                if (result != AudioEffect.SUCCESS || !legacy.enabled) {
                    throw IllegalStateException("传统 Equalizer 启用失败，返回码：$result")
                }
                legacyEffect = legacy
                isEnabled = true
                "DynamicsProcessing 初始化失败（${primaryError.message ?: primaryError.javaClass.simpleName}）；已回退到系统传统 Equalizer。实例已启用，控制权已取得，参数回读通过 ${verifiedBands}/${bandCount} 段。注意：这只证明 Session 0 EQ 实例接受参数，不证明所有应用/输出都经过它；是否覆盖输出仍需独立回采验证。"
            } catch (fallbackError: Throwable) {
                try { legacy?.setEnabled(false) } catch (_: Throwable) { }
                try { legacy?.release() } catch (_: Throwable) { }
                effect = null
                legacyEffect = null
                isEnabled = false
                "设备级 EQ 创建失败。DynamicsProcessing：${primaryError.javaClass.simpleName}: ${primaryError.message ?: "未知错误"}；传统 Equalizer 回退也失败：${fallbackError.javaClass.simpleName}: ${fallbackError.message ?: "未知错误"}"
            }
        }
    }

    @Synchronized
    fun disable() {
        try { effect?.setEnabled(false) } catch (_: Throwable) { }
        try { effect?.release() } catch (_: Throwable) { }
        try { legacyEffect?.setEnabled(false) } catch (_: Throwable) { }
        try { legacyEffect?.release() } catch (_: Throwable) { }
        effect = null
        legacyEffect = null
        isEnabled = false
    }
}
