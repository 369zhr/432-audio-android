package com.example.audi432

import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import android.os.Build

/**
 * Read-only inventory of effects exposed by Android's audio framework.
 * Descriptor metadata is capability evidence only; it never proves active processing.
 */
object GlobalAudioEffectInventory {
    fun scan(): String {
        return try {
            val effects = AudioEffect.queryEffects().orEmpty()
            val sessionZeroProbe = probeSessionZero()
            if (effects.isEmpty()) {
                return "系统未向普通应用公开可枚举的音效实现。\n$sessionZeroProbe\n这不等于系统绝对没有厂商私有音效。"
            }

            val sorted = effects.sortedWith(
                compareBy<AudioEffect.Descriptor>({ it.name.lowercase() }, { it.uuid.toString() })
            )
            val candidates = sorted.filter { descriptor ->
                val searchable = "${descriptor.name} ${descriptor.implementor}".lowercase()
                listOf("pitch", "pitch shift", "pitch-shift", "transpos", "frequency shift", "time stretch")
                    .any(searchable::contains)
            }
            val postProcessing = sorted.filter {
                it.connectMode == AudioEffect.EFFECT_POST_PROCESSING
            }

            buildString {
                append("Android API ${Build.VERSION.SDK_INT} · 发现 ${effects.size} 个系统音效描述。\n")
                append(sessionZeroProbe).append("\n\n")
                append("输出流/设备后处理模式：${postProcessing.size} 项。\n")
                if (postProcessing.isEmpty()) {
                    append("未枚举到 connectMode=Post Processing 的效果。\n")
                } else {
                    postProcessing.forEach {
                        append("• ${it.name}（${it.implementor}）\n")
                        append("  type=${it.type}；uuid=${it.uuid}\n")
                    }
                }
                append("\n名称疑似音高变换候选：${candidates.size} 项。\n")
                if (candidates.isEmpty()) {
                    append("按名称未发现明确的 Pitch Shift 候选。\n")
                } else {
                    candidates.forEach {
                        append("• ${it.name}（${it.implementor}） connect=${it.connectMode}\n")
                        append("  type=${it.type}；uuid=${it.uuid}\n")
                    }
                }
                append("\n系统效果清单（含类型 UUID、实例 UUID 和连接模式）：\n")
                sorted.take(40).forEach {
                    append("• ${it.name}（${it.implementor}）\n")
                    append("  type=${it.type}；uuid=${it.uuid}；connect=${it.connectMode}\n")
                }
                if (sorted.size > 40) append("……其余 ${sorted.size - 40} 项略。\n")
                append("\n判读边界：Post Processing 只说明效果声明了输出流/设备后处理连接模式，不代表它是变调器，也不代表当前输出已挂载。")
                append(" Session 0 EQ 探测只验证实例能否创建；Android 已将把 Insert 效果挂到全局输出混音的做法标记为弃用。")
                append(" 本扫描不会启用效果、修改参数或改变音频路由。")
            }
        } catch (error: Throwable) {
            "系统音效枚举失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        }
    }

    /**
     * Briefly creates (but never enables or changes) the standard global-mix
     * Equalizer instance. This is only an API/control probe, not proof of routing.
     */
    private fun probeSessionZero(): String {
        var equalizer: Equalizer? = null
        return try {
            equalizer = Equalizer(0, 0)
            "Session 0 EQ 实例：创建成功；控制权=${equalizer.hasControl()}；频段数=${equalizer.numberOfBands}；当前启用=${equalizer.enabled}；ID=${equalizer.id}。未启用或修改参数。"
        } catch (error: Throwable) {
            "Session 0 EQ 实例：创建失败（${error.javaClass.simpleName}: ${error.message ?: "未知错误"}）。"
        } finally {
            try { equalizer?.release() } catch (_: Throwable) { }
        }
    }
}
