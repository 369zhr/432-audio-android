package com.example.audi432

import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.os.Build

/**
 * Best-effort device output EQ using Android's legacy session-0 attachment.
 * Successful creation/control is reported separately from proven global routing.
 */
object GlobalOutputEqualizer {
    private var effect: DynamicsProcessing? = null
    @Volatile var isEnabled: Boolean = false
        private set

    @Synchronized
    fun enable(settings: EqSettings): String {
        if (Build.VERSION.SDK_INT < 28) return "系统版本不支持 DynamicsProcessing"
        disable()
        return try {
            val normalized = settings.normalized()
            if (!normalized.enabled) return "均衡器总开关已关闭；未启用设备级 EQ。"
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
            if (!created.hasControl()) {
                created.release()
                return "Session 0 效果实例已创建，但没有参数控制权；未启用。"
            }
            val result = created.setEnabled(true)
            if (result != AudioEffect.SUCCESS || !created.enabled) {
                created.release()
                return "Session 0 效果启用失败，系统返回码：" + result
            }
            effect = created
            isEnabled = true
            "Session 0 DynamicsProcessing 已创建并启用，16 段控制权已取得。系统是否将其应用到全部扬声器/耳机输出，仍需真机回采验证。"
        } catch (error: Throwable) {
            effect = null
            isEnabled = false
            "设备级 EQ 创建失败：" + error.javaClass.simpleName + ": " + (error.message ?: "未知错误")
        }
    }

    @Synchronized
    fun disable() {
        try { effect?.setEnabled(false) } catch (_: Throwable) { }
        try { effect?.release() } catch (_: Throwable) { }
        effect = null
        isEnabled = false
    }
}
