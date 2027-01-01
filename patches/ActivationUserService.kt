package com.example.audi432

import android.os.Build
import android.os.Process
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * Runs inside Shizuku's UserService process (normally UID 2000 / ADB Shell).
 * All commands are fixed, read-only diagnostics. No settings or audio routes are modified.
 */
class ActivationUserService : IActivationService.Stub() {
    override fun runDiagnostics(): String {
        val uid = Process.myUid()
        val identity = when (uid) {
            2000 -> "ADB Shell"
            0 -> "Root"
            else -> "UID " + uid
        }
        return "UserService 已启动；身份=" + identity +
            "；API=" + Build.VERSION.SDK_INT +
            "；设备=" + Build.DEVICE +
            "；型号=" + Build.MODEL +
            "；厂商=" + Build.MANUFACTURER
    }

    private data class CommandSpec(
        val title: String,
        val args: Array<String>,
        val filters: List<String> = emptyList(),
        val maxLines: Int = 60,
        val timeoutSeconds: Long = 4
    )

    /** Read-only inspection of the live audio framework and vendor effect registration. */
    override fun runAudioDiagnostics(): String {
        val audioKeywords = listOf(
            "effect", "session", "output", "mixer", "thread", "sample rate",
            "sampling rate", "device", "hal", "active", "track", "postprocess"
        )

        // Kotlin string template supplies a literal '$' to the shell script.
        val shellDollar = "\$"
        val configScript = """
            for root in /vendor/etc /odm/etc /system/etc; do
              [ -d "${shellDollar}root" ] || continue
              find "${shellDollar}root" -type f \( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \) 2>/dev/null
            done | while IFS= read -r f; do
              echo "=== ${shellDollar}f"
              grep -niE 'libraries|library|effects|effect|uuid|postprocess|stream|apply|path' "${shellDollar}f" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec(
                "系统构建信息",
                arrayOf(
                    "sh", "-c",
                    "echo SDK=\$(getprop ro.build.version.sdk); echo PLATFORM=\$(getprop ro.board.platform); echo DEVICE=\$(getprop ro.product.device); echo FINGERPRINT=\$(getprop ro.build.fingerprint)"
                ),
                maxLines = 8
            ),
            CommandSpec(
                "音效配置及注册信息",
                arrayOf(
                    "sh", "-c",
                    "for root in /vendor/etc /odm/etc /product/etc /system_ext/etc /system/etc; do [ -d \"\$root\" ] || continue; find \"\$root\" -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' -o -name 'audio_effects.conf' \\) 2>/dev/null; done | while IFS= read -r f; do echo \"=== \$f\"; grep -niE -C 4 'libraries|library|effects|effect|uuid|postprocess|stream|apply|path|preprocess' \"\$f\" 2>/dev/null | head -n 220; done"
                ),
                maxLines = 160
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "for d in /vendor/lib64/soundfx /vendor/lib/soundfx /odm/lib64/soundfx /odm/lib/soundfx /product/lib64/soundfx /product/lib/soundfx /system_ext/lib64/soundfx /system_ext/lib/soundfx; do if [ -d \"\$d\" ]; then echo \"=== \$d\"; ls -la \"\$d\"; fi; done; true"),
                maxLines = 60
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 80,
                timeoutSeconds = 6
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 80,
                timeoutSeconds = 6
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：")
            .append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
            .append("（").append(Build.DEVICE).append("）；API ")
            .append(Build.VERSION.SDK_INT).append("；UID ").append(Process.myUid()).append("\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdoutFuture: CompletableFuture<List<String>>? = null
        var stderrFuture: CompletableFuture<List<String>>? = null
        try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val outFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val errFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdoutFuture = outFuture
            stderrFuture = errFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                outFuture.cancel(true)
                errFuture.cancel(true)
                return "命令超时（" + spec.timeoutSeconds + " 秒）：" + spec.args.joinToString(" ")
            }

            val output = outFuture.get(2, TimeUnit.SECONDS)
            val errors = errFuture.get(2, TimeUnit.SECONDS)
            // Keep nearby lines around each match. Filtering individual lines used to
            // discard the surrounding XML effect/library blocks and AudioFlinger chain
            // headers, making UUID-to-library and session-to-effect relationships unreadable.
            val selected = if (spec.filters.isEmpty()) {
                output
            } else {
                val include = BooleanArray(output.size)
                output.forEachIndexed { index, line ->
                    val lower = line.lowercase()
                    if (spec.filters.any { lower.contains(it) }) {
                        for (nearby in (index - 3).coerceAtLeast(0)..(index + 3).coerceAtMost(output.lastIndex)) {
                            include[nearby] = true
                        }
                    }
                }
                val indices = include.indices.filter { include[it] }
                buildList {
                    var previous = -2
                    indices.forEach { index ->
                        if (index > previous + 1) add("…（中间省略）…")
                        add(output[index])
                        previous = index
                    }
                }
            }

            return buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                    if (spec.filters.isNotEmpty()) append("（保留匹配行前后各 3 行上下文）\n")
                }
                if (errors.isNotEmpty()) {
                    append("stderr：")
                    errors.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            return "读取失败：" + error.javaClass.simpleName + "：" + (error.message ?: "未知错误")
        } finally {
            try { stdoutFuture?.cancel(true) } catch (_: Throwable) { }
            try { stderrFuture?.cancel(true) } catch (_: Throwable) { }
            try { process?.destroy() } catch (_: Throwable) { }
        }
    }

    private fun readLines(stream: java.io.InputStream): List<String> {
        val collected = ArrayList<String>(300)
        BufferedReader(InputStreamReader(stream)).use { reader ->
            while (true) {
                val line = reader.readLine() ?: break
                if (collected.size < 300) collected.add(line)
            }
        }
        return collected
    }
}
