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
            else -> "UID $uid"
        }
        return "UserService 已启动；身份=$identity；API=${Build.VERSION.SDK_INT}；设备=${Build.DEVICE}；型号=${Build.MODEL}；厂商=${Build.MANUFACTURER}"
    }

    private data class CommandSpec(
        val title: String,
        val args: Array<String>,
        val filters: List<String> = emptyList(),
        val maxLines: Int = 60,
        val timeoutSeconds: Long = 8
    )

    /** Read-only inspection of the live audio framework and vendor effect registration. */
    override fun runAudioDiagnostics(): String {
        val audioKeywords = listOf(
            "effect", "session", "output", "mixer", "thread", "sample rate",
            "sampling rate", "device", "hal", "active", "track", "postprocess"
        )
        val configScript = """
            for root in /vendor/etc /odm/etc /system/etc; do
              [ -d "${'$'}root" ] || continue
              find "${'$'}root" -type f \( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \) 2>/dev/null
            done | while IFS= read -r f; do
              echo "=== ${'$'}f"
              grep -niE 'libraries|library|effects|effect|uuid|postprocess|stream|apply|path' "${'$'}f" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec("进程身份", arrayOf("id"), maxLines = 4),
            CommandSpec("Android 版本", arrayOf("getprop", "ro.build.version.sdk"), maxLines = 4),
            CommandSpec("设备代号", arrayOf("getprop", "ro.product.device"), maxLines = 4),
            CommandSpec("平台标识", arrayOf("getprop", "ro.board.platform"), maxLines = 4),
            CommandSpec("系统构建指纹", arrayOf("getprop", "ro.build.fingerprint"), maxLines = 4),
            CommandSpec(
                "音频相关系统服务",
                arrayOf("sh", "-c", "service list 2>/dev/null; dumpsys -l 2>/dev/null"),
                listOf("audio", "effect", "flinger", "sound"),
                maxLines = 80
            ),
            CommandSpec(
                "音效配置文件位置",
                arrayOf(
                    "sh", "-c",
                    "find /vendor/etc /odm/etc /system/etc -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \\) 2>/dev/null"
                ),
                maxLines = 40
            ),
            CommandSpec(
                "音效配置注册内容",
                arrayOf("sh", "-c", configScript),
                maxLines = 140
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "ls -la /vendor/lib64/soundfx /vendor/lib/soundfx 2>&1"),
                maxLines = 80
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：${Build.MANUFACTURER} ${Build.MODEL}（${Build.DEVICE}）；API ${Build.VERSION.SDK_INT}；UID ${Process.myUid()}\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdout: CompletableFuture<List<String>>? = null
        var stderr: CompletableFuture<List<String>>? = null
        return try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val stdoutFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val stderrFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdout = stdoutFuture
            stderr = stderrFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                stdoutFuture.cancel(true)
                stderrFuture.cancel(true)
                return "命令超时（${spec.timeoutSeconds} 秒）：${spec.args.joinToString(" ")}"
            }

            val out = stdoutFuture.get(2, TimeUnit.SECONDS)
            val err = stderrFuture.get(2, TimeUnit.SECONDS)
            val selected = if (spec.filters.isEmpty()) out else out.filter { line ->
                val lower = line.lowercase()
                spec.filters.any(lower::contains)
            }
            buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                }
                if (err.isNotEmpty()) {
                    append("stderr：")
                    err.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            "读取失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        } finally {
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
}root" -type f \( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \) 2>/dev/null
            done | while IFS= read -r f; do
              echo "=== \$f"
              grep -niE 'libraries|library|effects|effect|uuid|postprocess|stream|apply|path' "\$f" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec("进程身份", arrayOf("id"), maxLines = 4),
            CommandSpec("Android 版本", arrayOf("getprop", "ro.build.version.sdk"), maxLines = 4),
            CommandSpec("设备代号", arrayOf("getprop", "ro.product.device"), maxLines = 4),
            CommandSpec("平台标识", arrayOf("getprop", "ro.board.platform"), maxLines = 4),
            CommandSpec("系统构建指纹", arrayOf("getprop", "ro.build.fingerprint"), maxLines = 4),
            CommandSpec(
                "音频相关系统服务",
                arrayOf("sh", "-c", "service list 2>/dev/null; dumpsys -l 2>/dev/null"),
                listOf("audio", "effect", "flinger", "sound"),
                maxLines = 80
            ),
            CommandSpec(
                "音效配置文件位置",
                arrayOf(
                    "sh", "-c",
                    "find /vendor/etc /odm/etc /system/etc -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \\) 2>/dev/null"
                ),
                maxLines = 40
            ),
            CommandSpec(
                "音效配置注册内容",
                arrayOf("sh", "-c", configScript),
                maxLines = 140
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "ls -la /vendor/lib64/soundfx /vendor/lib/soundfx 2>&1"),
                maxLines = 80
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：${Build.MANUFACTURER} ${Build.MODEL}（${Build.DEVICE}）；API ${Build.VERSION.SDK_INT}；UID ${Process.myUid()}\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdout: CompletableFuture<List<String>>? = null
        var stderr: CompletableFuture<List<String>>? = null
        return try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val stdoutFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val stderrFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdout = stdoutFuture
            stderr = stderrFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                stdoutFuture.cancel(true)
                stderrFuture.cancel(true)
                return "命令超时（${spec.timeoutSeconds} 秒）：${spec.args.joinToString(" ")}"
            }

            val out = stdoutFuture.get(2, TimeUnit.SECONDS)
            val err = stderrFuture.get(2, TimeUnit.SECONDS)
            val selected = if (spec.filters.isEmpty()) out else out.filter { line ->
                val lower = line.lowercase()
                spec.filters.any(lower::contains)
            }
            buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                }
                if (err.isNotEmpty()) {
                    append("stderr：")
                    err.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            "读取失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        } finally {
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
}f"
              grep -niE 'libraries|library|effects|effect|uuid|postprocess|stream|apply|path' "${'" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec("进程身份", arrayOf("id"), maxLines = 4),
            CommandSpec("Android 版本", arrayOf("getprop", "ro.build.version.sdk"), maxLines = 4),
            CommandSpec("设备代号", arrayOf("getprop", "ro.product.device"), maxLines = 4),
            CommandSpec("平台标识", arrayOf("getprop", "ro.board.platform"), maxLines = 4),
            CommandSpec("系统构建指纹", arrayOf("getprop", "ro.build.fingerprint"), maxLines = 4),
            CommandSpec(
                "音频相关系统服务",
                arrayOf("sh", "-c", "service list 2>/dev/null; dumpsys -l 2>/dev/null"),
                listOf("audio", "effect", "flinger", "sound"),
                maxLines = 80
            ),
            CommandSpec(
                "音效配置文件位置",
                arrayOf(
                    "sh", "-c",
                    "find /vendor/etc /odm/etc /system/etc -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \\) 2>/dev/null"
                ),
                maxLines = 40
            ),
            CommandSpec(
                "音效配置注册内容",
                arrayOf("sh", "-c", configScript),
                maxLines = 140
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "ls -la /vendor/lib64/soundfx /vendor/lib/soundfx 2>&1"),
                maxLines = 80
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：${Build.MANUFACTURER} ${Build.MODEL}（${Build.DEVICE}）；API ${Build.VERSION.SDK_INT}；UID ${Process.myUid()}\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdout: CompletableFuture<List<String>>? = null
        var stderr: CompletableFuture<List<String>>? = null
        return try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val stdoutFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val stderrFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdout = stdoutFuture
            stderr = stderrFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                stdoutFuture.cancel(true)
                stderrFuture.cancel(true)
                return "命令超时（${spec.timeoutSeconds} 秒）：${spec.args.joinToString(" ")}"
            }

            val out = stdoutFuture.get(2, TimeUnit.SECONDS)
            val err = stderrFuture.get(2, TimeUnit.SECONDS)
            val selected = if (spec.filters.isEmpty()) out else out.filter { line ->
                val lower = line.lowercase()
                spec.filters.any(lower::contains)
            }
            buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                }
                if (err.isNotEmpty()) {
                    append("stderr：")
                    err.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            "读取失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        } finally {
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
}root" -type f \( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \) 2>/dev/null
            done | while IFS= read -r f; do
              echo "=== \$f"
              grep -niE 'libraries|library|effects|effect|uuid|postprocess|stream|apply|path' "\$f" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec("进程身份", arrayOf("id"), maxLines = 4),
            CommandSpec("Android 版本", arrayOf("getprop", "ro.build.version.sdk"), maxLines = 4),
            CommandSpec("设备代号", arrayOf("getprop", "ro.product.device"), maxLines = 4),
            CommandSpec("平台标识", arrayOf("getprop", "ro.board.platform"), maxLines = 4),
            CommandSpec("系统构建指纹", arrayOf("getprop", "ro.build.fingerprint"), maxLines = 4),
            CommandSpec(
                "音频相关系统服务",
                arrayOf("sh", "-c", "service list 2>/dev/null; dumpsys -l 2>/dev/null"),
                listOf("audio", "effect", "flinger", "sound"),
                maxLines = 80
            ),
            CommandSpec(
                "音效配置文件位置",
                arrayOf(
                    "sh", "-c",
                    "find /vendor/etc /odm/etc /system/etc -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \\) 2>/dev/null"
                ),
                maxLines = 40
            ),
            CommandSpec(
                "音效配置注册内容",
                arrayOf("sh", "-c", configScript),
                maxLines = 140
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "ls -la /vendor/lib64/soundfx /vendor/lib/soundfx 2>&1"),
                maxLines = 80
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：${Build.MANUFACTURER} ${Build.MODEL}（${Build.DEVICE}）；API ${Build.VERSION.SDK_INT}；UID ${Process.myUid()}\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdout: CompletableFuture<List<String>>? = null
        var stderr: CompletableFuture<List<String>>? = null
        return try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val stdoutFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val stderrFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdout = stdoutFuture
            stderr = stderrFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                stdoutFuture.cancel(true)
                stderrFuture.cancel(true)
                return "命令超时（${spec.timeoutSeconds} 秒）：${spec.args.joinToString(" ")}"
            }

            val out = stdoutFuture.get(2, TimeUnit.SECONDS)
            val err = stderrFuture.get(2, TimeUnit.SECONDS)
            val selected = if (spec.filters.isEmpty()) out else out.filter { line ->
                val lower = line.lowercase()
                spec.filters.any(lower::contains)
            }
            buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                }
                if (err.isNotEmpty()) {
                    append("stderr：")
                    err.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            "读取失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        } finally {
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
}f" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec("进程身份", arrayOf("id"), maxLines = 4),
            CommandSpec("Android 版本", arrayOf("getprop", "ro.build.version.sdk"), maxLines = 4),
            CommandSpec("设备代号", arrayOf("getprop", "ro.product.device"), maxLines = 4),
            CommandSpec("平台标识", arrayOf("getprop", "ro.board.platform"), maxLines = 4),
            CommandSpec("系统构建指纹", arrayOf("getprop", "ro.build.fingerprint"), maxLines = 4),
            CommandSpec(
                "音频相关系统服务",
                arrayOf("sh", "-c", "service list 2>/dev/null; dumpsys -l 2>/dev/null"),
                listOf("audio", "effect", "flinger", "sound"),
                maxLines = 80
            ),
            CommandSpec(
                "音效配置文件位置",
                arrayOf(
                    "sh", "-c",
                    "find /vendor/etc /odm/etc /system/etc -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \\) 2>/dev/null"
                ),
                maxLines = 40
            ),
            CommandSpec(
                "音效配置注册内容",
                arrayOf("sh", "-c", configScript),
                maxLines = 140
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "ls -la /vendor/lib64/soundfx /vendor/lib/soundfx 2>&1"),
                maxLines = 80
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：${Build.MANUFACTURER} ${Build.MODEL}（${Build.DEVICE}）；API ${Build.VERSION.SDK_INT}；UID ${Process.myUid()}\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdout: CompletableFuture<List<String>>? = null
        var stderr: CompletableFuture<List<String>>? = null
        return try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val stdoutFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val stderrFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdout = stdoutFuture
            stderr = stderrFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                stdoutFuture.cancel(true)
                stderrFuture.cancel(true)
                return "命令超时（${spec.timeoutSeconds} 秒）：${spec.args.joinToString(" ")}"
            }

            val out = stdoutFuture.get(2, TimeUnit.SECONDS)
            val err = stderrFuture.get(2, TimeUnit.SECONDS)
            val selected = if (spec.filters.isEmpty()) out else out.filter { line ->
                val lower = line.lowercase()
                spec.filters.any(lower::contains)
            }
            buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                }
                if (err.isNotEmpty()) {
                    append("stderr：")
                    err.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            "读取失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        } finally {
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
}root" -type f \( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \) 2>/dev/null
            done | while IFS= read -r f; do
              echo "=== ${'"
              grep -niE 'libraries|library|effects|effect|uuid|postprocess|stream|apply|path' "\$f" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec("进程身份", arrayOf("id"), maxLines = 4),
            CommandSpec("Android 版本", arrayOf("getprop", "ro.build.version.sdk"), maxLines = 4),
            CommandSpec("设备代号", arrayOf("getprop", "ro.product.device"), maxLines = 4),
            CommandSpec("平台标识", arrayOf("getprop", "ro.board.platform"), maxLines = 4),
            CommandSpec("系统构建指纹", arrayOf("getprop", "ro.build.fingerprint"), maxLines = 4),
            CommandSpec(
                "音频相关系统服务",
                arrayOf("sh", "-c", "service list 2>/dev/null; dumpsys -l 2>/dev/null"),
                listOf("audio", "effect", "flinger", "sound"),
                maxLines = 80
            ),
            CommandSpec(
                "音效配置文件位置",
                arrayOf(
                    "sh", "-c",
                    "find /vendor/etc /odm/etc /system/etc -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \\) 2>/dev/null"
                ),
                maxLines = 40
            ),
            CommandSpec(
                "音效配置注册内容",
                arrayOf("sh", "-c", configScript),
                maxLines = 140
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "ls -la /vendor/lib64/soundfx /vendor/lib/soundfx 2>&1"),
                maxLines = 80
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：${Build.MANUFACTURER} ${Build.MODEL}（${Build.DEVICE}）；API ${Build.VERSION.SDK_INT}；UID ${Process.myUid()}\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdout: CompletableFuture<List<String>>? = null
        var stderr: CompletableFuture<List<String>>? = null
        return try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val stdoutFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val stderrFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdout = stdoutFuture
            stderr = stderrFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                stdoutFuture.cancel(true)
                stderrFuture.cancel(true)
                return "命令超时（${spec.timeoutSeconds} 秒）：${spec.args.joinToString(" ")}"
            }

            val out = stdoutFuture.get(2, TimeUnit.SECONDS)
            val err = stderrFuture.get(2, TimeUnit.SECONDS)
            val selected = if (spec.filters.isEmpty()) out else out.filter { line ->
                val lower = line.lowercase()
                spec.filters.any(lower::contains)
            }
            buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                }
                if (err.isNotEmpty()) {
                    append("stderr：")
                    err.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            "读取失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        } finally {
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
}f"
              grep -niE 'libraries|library|effects|effect|uuid|postprocess|stream|apply|path' "${'" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec("进程身份", arrayOf("id"), maxLines = 4),
            CommandSpec("Android 版本", arrayOf("getprop", "ro.build.version.sdk"), maxLines = 4),
            CommandSpec("设备代号", arrayOf("getprop", "ro.product.device"), maxLines = 4),
            CommandSpec("平台标识", arrayOf("getprop", "ro.board.platform"), maxLines = 4),
            CommandSpec("系统构建指纹", arrayOf("getprop", "ro.build.fingerprint"), maxLines = 4),
            CommandSpec(
                "音频相关系统服务",
                arrayOf("sh", "-c", "service list 2>/dev/null; dumpsys -l 2>/dev/null"),
                listOf("audio", "effect", "flinger", "sound"),
                maxLines = 80
            ),
            CommandSpec(
                "音效配置文件位置",
                arrayOf(
                    "sh", "-c",
                    "find /vendor/etc /odm/etc /system/etc -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \\) 2>/dev/null"
                ),
                maxLines = 40
            ),
            CommandSpec(
                "音效配置注册内容",
                arrayOf("sh", "-c", configScript),
                maxLines = 140
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "ls -la /vendor/lib64/soundfx /vendor/lib/soundfx 2>&1"),
                maxLines = 80
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：${Build.MANUFACTURER} ${Build.MODEL}（${Build.DEVICE}）；API ${Build.VERSION.SDK_INT}；UID ${Process.myUid()}\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdout: CompletableFuture<List<String>>? = null
        var stderr: CompletableFuture<List<String>>? = null
        return try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val stdoutFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val stderrFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdout = stdoutFuture
            stderr = stderrFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                stdoutFuture.cancel(true)
                stderrFuture.cancel(true)
                return "命令超时（${spec.timeoutSeconds} 秒）：${spec.args.joinToString(" ")}"
            }

            val out = stdoutFuture.get(2, TimeUnit.SECONDS)
            val err = stderrFuture.get(2, TimeUnit.SECONDS)
            val selected = if (spec.filters.isEmpty()) out else out.filter { line ->
                val lower = line.lowercase()
                spec.filters.any(lower::contains)
            }
            buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                }
                if (err.isNotEmpty()) {
                    append("stderr：")
                    err.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            "读取失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        } finally {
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
}f" 2>/dev/null | head -n 100
            done
        """.trimIndent()

        val commands = listOf(
            CommandSpec("进程身份", arrayOf("id"), maxLines = 4),
            CommandSpec("Android 版本", arrayOf("getprop", "ro.build.version.sdk"), maxLines = 4),
            CommandSpec("设备代号", arrayOf("getprop", "ro.product.device"), maxLines = 4),
            CommandSpec("平台标识", arrayOf("getprop", "ro.board.platform"), maxLines = 4),
            CommandSpec("系统构建指纹", arrayOf("getprop", "ro.build.fingerprint"), maxLines = 4),
            CommandSpec(
                "音频相关系统服务",
                arrayOf("sh", "-c", "service list 2>/dev/null; dumpsys -l 2>/dev/null"),
                listOf("audio", "effect", "flinger", "sound"),
                maxLines = 80
            ),
            CommandSpec(
                "音效配置文件位置",
                arrayOf(
                    "sh", "-c",
                    "find /vendor/etc /odm/etc /system/etc -type f \\( -name 'audio_effects.xml' -o -name 'audio_effects_config.xml' -o -name 'audio_effects*.xml' \\) 2>/dev/null"
                ),
                maxLines = 40
            ),
            CommandSpec(
                "音效配置注册内容",
                arrayOf("sh", "-c", configScript),
                maxLines = 140
            ),
            CommandSpec(
                "厂商音效库",
                arrayOf("sh", "-c", "ls -la /vendor/lib64/soundfx /vendor/lib/soundfx 2>&1"),
                maxLines = 80
            ),
            CommandSpec(
                "AudioFlinger 实时状态",
                arrayOf("dumpsys", "media.audio_flinger"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            ),
            CommandSpec(
                "AudioPolicy 实时状态",
                arrayOf("dumpsys", "media.audio_policy"),
                audioKeywords,
                maxLines = 90,
                timeoutSeconds = 10
            )
        )

        val report = StringBuilder()
        report.append("只读音频框架诊断；不会启用效果、改参数或改变路由。\n")
        report.append("设备：${Build.MANUFACTURER} ${Build.MODEL}（${Build.DEVICE}）；API ${Build.VERSION.SDK_INT}；UID ${Process.myUid()}\n")
        commands.forEach { spec ->
            report.append("\n--- ").append(spec.title).append(" ---\n")
            report.append(execute(spec)).append("\n")
        }
        return report.toString().take(18000)
    }

    private fun execute(spec: CommandSpec): String {
        var process: java.lang.Process? = null
        var stdout: CompletableFuture<List<String>>? = null
        var stderr: CompletableFuture<List<String>>? = null
        return try {
            val active = Runtime.getRuntime().exec(spec.args)
            process = active
            val stdoutFuture = CompletableFuture.supplyAsync { readLines(active.inputStream) }
            val stderrFuture = CompletableFuture.supplyAsync { readLines(active.errorStream) }
            stdout = stdoutFuture
            stderr = stderrFuture

            if (!active.waitFor(spec.timeoutSeconds, TimeUnit.SECONDS)) {
                active.destroyForcibly()
                stdoutFuture.cancel(true)
                stderrFuture.cancel(true)
                return "命令超时（${spec.timeoutSeconds} 秒）：${spec.args.joinToString(" ")}"
            }

            val out = stdoutFuture.get(2, TimeUnit.SECONDS)
            val err = stderrFuture.get(2, TimeUnit.SECONDS)
            val selected = if (spec.filters.isEmpty()) out else out.filter { line ->
                val lower = line.lowercase()
                spec.filters.any(lower::contains)
            }
            buildString {
                if (selected.isEmpty()) {
                    append("无可读取的匹配信息；退出码=").append(active.exitValue())
                } else {
                    selected.take(spec.maxLines).forEach { append(it.take(300)).append('\n') }
                    if (selected.size > spec.maxLines) append("（已截断）\n")
                }
                if (err.isNotEmpty()) {
                    append("stderr：")
                    err.take(8).forEach { append(it.take(240)).append('\n') }
                }
            }.trim()
        } catch (error: Throwable) {
            "读取失败：${error.javaClass.simpleName}: ${error.message ?: "未知错误"}"
        } finally {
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
