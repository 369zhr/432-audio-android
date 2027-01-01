package com.example.audi432

import android.media.audiofx.AudioEffect

/**
 * Read-only inventory of effects exposed by the Android audio framework.
 * Descriptor names alone cannot prove that an effect changes pitch.
 */
object GlobalAudioEffectInventory {
    fun scan(): String {
        return try {
            val effects = AudioEffect.queryEffects().orEmpty()
            if (effects.isEmpty()) {
                return "系统未向普通应用公开可枚举的音效实现。\n这不等于系统绝对没有厂商私有音效。"
            }

            val sorted = effects.sortedWith(
                compareBy<AudioEffect.Descriptor>({ it.name.lowercase() }, { it.uuid.toString() })
            )
            val candidates = sorted.filter { descriptor ->
                val searchable = "${descriptor.name} ${descriptor.implementor}".lowercase()
                listOf("pitch", "pitch shift", "pitch-shift", "transpos", "frequency shift", "time stretch")
                    .any(searchable::contains)
            }

            buildString {
                append("发现 ${effects.size} 个系统音效描述。\n")
                if (candidates.isEmpty()) {
                    append("按名称未发现明确的音高变换候选。\n")
                    append("注意：厂商效果器可能使用非描述性名称；需结合 UUID、厂商资料和实际试听验证。\n")
                } else {
                    append("名称疑似音高变换候选：\n")
                    candidates.forEach {
                        append("• ${it.name}（${it.implementor}） UUID=${it.uuid}\n")
                    }
                }
                append("\n系统效果清单（含类型 UUID、实例 UUID 和连接模式）：\n")
                sorted.take(32).forEach {
                    append("• ${it.name}（${it.implementor}）\n")
                    append("  type=${it.type}；uuid=${it.uuid}；connect=${it.connectMode}\n")
                }
                if (sorted.size > 32) append("……其余 ${sorted.size - 32} 项略。\n")
                append("\n此扫描只枚举描述，不创建或启用效果。发现 EQ / DynamicsProcessing 不代表具备 Pitch Shift。")
            }
        } catch (error: Throwable) {
            "系统音效枚举失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        }
    }
}
