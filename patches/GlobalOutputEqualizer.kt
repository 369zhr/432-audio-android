package com.example.audi432

import android.media.audiofx.Equalizer

/**
 * Experimental output-mix equalizer. Session 0 requests an effect on the
 * device output mix; Android/OEM implementations may reject or limit it.
 * This is an EQ probe, not pitch shifting or proof of universal coverage.
 */
internal object GlobalOutputEqualizer {
    private var equalizer: Equalizer? = null

    @Synchronized
    fun enable(): String = try {
        val current = equalizer ?: Equalizer(0, 0).also { equalizer = it }
        if (!current.hasControl()) {
            current.release()
            equalizer = null
            "设备未授予输出混音效果控制权"
        } else {
            current.enabled = true
            if (current.enabled) "输出混音均衡器已请求启用；覆盖范围需真机验证"
            else "设备未能启用输出混音均衡器"
        }
    } catch (t: Throwable) {
        equalizer = null
        "系统输出效果不可用：${t.message ?: t.javaClass.simpleName}"
    }

    @Synchronized
    fun setGainDb(gainDb: Float): String {
        val current = equalizer ?: return "请先启用输出混音均衡器"
        return try {
            if (!current.hasControl() || !current.enabled) return "输出效果控制权不可用，请重新启用"
            val range = current.bandLevelRange
            val millibels = (gainDb.coerceIn(-9f, 9f) * 100f).toInt()
                .coerceIn(range[0].toInt(), range[1].toInt()).toShort()
            for (band in 0 until current.numberOfBands.toInt()) {
                current.setBandLevel(band.toShort(), millibels)
            }
            "均衡器各频段增益已设为 ${millibels / 100f} dB"
        } catch (t: Throwable) {
            "设置失败：${t.message ?: t.javaClass.simpleName}"
        }
    }

    @Synchronized
    fun disable(): String {
        val current = equalizer ?: return "输出混音均衡器当前未启用"
        return try {
            current.enabled = false
            current.release()
            equalizer = null
            "输出混音均衡器已关闭"
        } catch (t: Throwable) {
            equalizer = null
            "关闭时发生异常：${t.message ?: t.javaClass.simpleName}"
        }
    }
}
