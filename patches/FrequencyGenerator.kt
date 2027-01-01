package com.example.audi432

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
internal fun FrequencyGeneratorCard() {
    var hz by remember { mutableFloatStateOf(440f) }
    var playing by remember { mutableStateOf(false) }
    val generator = remember { SineFrequencyGenerator() }
    var dspPlaying by remember { mutableStateOf(false) }
    var dspReading by remember { mutableStateOf<Double?>(null) }
    val dspProbe = remember { TuningDspProbe { dspReading = it } }
    DisposableEffect(Unit) { onDispose { dspProbe.stop() } }
    DisposableEffect(Unit) { onDispose { generator.stop() } }
    Card {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("可调频率发生器", style = MaterialTheme.typography.titleLarge)
            Text("连续纯音测试源。默认 440 Hz，可拖动调节或选择常用频率。", style = MaterialTheme.typography.bodySmall)
            Text("%.2f Hz".format(hz), style = MaterialTheme.typography.displayMedium)
            Slider(value = hz, onValueChange = { hz = it; generator.setFrequency(it) }, valueRange = 80f..1200f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(128f, 220f, 256f, 432f).forEach {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { hz = it; generator.setFrequency(it) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                    ) { Text(it.toInt().toString()) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(440f, 512f, 880f).forEach {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { hz = it; generator.setFrequency(it) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                    ) { Text(it.toInt().toString()) }
                }
                Spacer(Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    if (playing) { generator.stop(); playing = false }
                    else {
                        dspProbe.stop()
                        dspPlaying = false
                        playing = generator.start(hz) { playing = false }
                    }
                }) { Text(if (playing) "停止原始音" else "播放原始音（不应用音律）") }
                OutlinedButton(onClick = { hz = 440f; generator.setFrequency(hz) }) { Text("重置") }
            }
            Text(if (playing) "正在输出原始测试音：%.2f Hz".format(hz) else "发生器已停止")
            val selectedPitch = ToneSession.currentPitch
            val tuningRatio = ToneSession.audioPitchRatio
            Text("音律 DSP 校准: ${selectedPitch.name} · 目标音 %.2f Hz".format(selectedPitch.frequencyHz))
            if (abs(tuningRatio - 1.0) < 0.000001) {
                Text(
                    "当前选中目标恰好为 440 Hz，因此输入不会改变。选择其他宫、商、角、徵、羽或十二律目标后，处理输出应随目标频率改变。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("当前选音映射比例: %.7f× · 440 Hz 输入理论输出: %.2f Hz".format(
                tuningRatio, 440.0 * tuningRatio
            ), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    if (dspPlaying) {
                        dspProbe.stop()
                        dspPlaying = false
                    } else {
                        generator.stop()
                        playing = false
                        dspPlaying = dspProbe.start()
                    }
                }) { Text(if (dspPlaying) "停止处理后校准音" else "播放处理后校准音") }
            }
            Text(
                dspReading?.let { "SoundTouch 处理后 PCM 主峰: %.2f Hz".format(it) }
                    ?: "SoundTouch 处理后 PCM 主峰: 等待有效测量",
                style = MaterialTheme.typography.bodyMedium
            )
            val measuredDeviation = dspReading?.let {
                TuningEngine.deviationCents(it, selectedPitch.frequencyHz)
            }
            Text(
                measuredDeviation?.let {
                    "处理后 PCM 相对当前目标偏差：%+.1f 音分".format(it)
                } ?: "处理后 PCM 目标偏差：等待有效测量",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "本次目标映射：440 Hz × %.7f = %.2f Hz".format(
                    tuningRatio, 440.0 * tuningRatio
                ),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "处理后校准音会把 440 Hz 信号送入 SoundTouch，按当前选中的宫商角徵羽或十二律目标频率进行整体移调，再测量 DSP 输出 PCM。它只验证本应用内部 DSP；不是设备级/系统全局处理，不是完整复音非平均律重渲染，也不是扬声器回采。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "注意：此数值是送入 Android 音频系统的原始频率，不是处理后的实测值。发生器能发声不代表全局变调已生效；最终还需独立回采输出并测量频率。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private class SineFrequencyGenerator {
    @Volatile private var hz = 440.0
    @Volatile private var running = false
    @Volatile private var track: AudioTrack? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun setFrequency(value: Float) { if (value.isFinite()) hz = value.toDouble().coerceIn(80.0, 1200.0) }

    @Synchronized fun start(value: Float, onStopped: () -> Unit): Boolean {
        if (running) return true
        setFrequency(value)
        val rate = 48_000
        val minimum = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minimum <= 0) return false
        val audio = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minimum, 4096))
                .setTransferMode(AudioTrack.MODE_STREAM).build()
        } catch (_: Throwable) { return false }
        if (audio.state != AudioTrack.STATE_INITIALIZED) { audio.release(); return false }
        track = audio
        running = true
        Thread({
            val buffer = ShortArray(1024)
            var phase = 0.0
            try {
                audio.play()
                while (running) {
                    val step = 2.0 * PI * hz / rate
                    for (i in buffer.indices) {
                        buffer[i] = (sin(phase) * 5200.0).toInt().toShort()
                        phase += step
                        if (phase >= 2.0 * PI) phase -= 2.0 * PI
                    }
                    if (audio.write(buffer, 0, buffer.size) < 0) break
                }
            } catch (_: Throwable) {
            } finally {
                synchronized(this) {
                    running = false
                    val wasActive = synchronized(this) {
                        if (track === audio) {
                            track = null
                            running = false
                            true
                        } else false
                    }
                    if (wasActive) {
                        try { audio.stop() } catch (_: Throwable) {}
                        try { audio.release() } catch (_: Throwable) {}
                        mainHandler.post { onStopped() }
                    }
                }
            }
        }, "432-frequency-generator").apply { isDaemon = true; start() }
        return true
    }

    @Synchronized fun stop() {
        running = false
        val audio = track
        track = null
        try { audio?.pause() } catch (_: Throwable) {}
        try { audio?.flush() } catch (_: Throwable) {}
        try { audio?.stop() } catch (_: Throwable) {}
        try { audio?.release() } catch (_: Throwable) {}
    }
}
/** Application-local DSP calibration path. It does not intercept other apps' audio. */
private class TuningDspProbe(private val onReading: (Double?) -> Unit) {
    @Volatile private var running = false
    @Volatile private var track: AudioTrack? = null
    @Volatile private var engine: SoundTouchEngine? = null
    @Volatile private var workerThread: Thread? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    @Synchronized fun start(): Boolean {
        if (running) return true
        if (!SoundTouchEngine.nativeAvailable) return false
        val rate = 48_000
        val minimum = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minimum <= 0) return false
        val audio = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minimum * 2, 16_384))
                .setTransferMode(AudioTrack.MODE_STREAM).build()
        } catch (_: Throwable) { return false }
        if (audio.state != AudioTrack.STATE_INITIALIZED) { audio.release(); return false }
        val dsp = try { SoundTouchEngine(rate, 1, ToneSession.audioPitchRatio) }
            catch (_: Throwable) { audio.release(); return false }
        track = audio
        engine = dsp
        running = true
        val worker = Thread({
            var phase = 0.0
            val input = ShortArray(16_384)
            try {
                audio.play()
                while (running) {
                    val increment = 2.0 * PI * 440.0 / rate
                    for (i in input.indices) {
                        input[i] = (sin(phase) * 9000.0).toInt().toShort()
                        phase += increment
                        if (phase >= 2.0 * PI) phase -= 2.0 * PI
                    }
                    // Bind the DSP ratio to one immutable selection snapshot per PCM block.
                    val target = ToneSession.audioTuningTarget
                    dsp.setPitchRatio(target.pitchRatio.coerceIn(0.5, 2.0))
                    val output = dsp.process(input)
                    if (output.size >= 8192) {
                        val reading = FrequencyAnalyzer.dominantFrequency(output, rate, 100.0, 1000.0)?.dominantFrequencyHz
                        if (reading != null) mainHandler.post { if (running) onReading(reading) }
                    }
                    var offset = 0
                    while (running && offset < output.size) {
                        val written = audio.write(output, offset, output.size - offset)
                        if (written <= 0) break
                        offset += written
                    }
                }
            } catch (_: Throwable) {
            } finally {
                synchronized(this) {
                    if (track === audio) {
                        running = false
                        track = null
                        engine = null
                        workerThread = null
                        try { audio.stop() } catch (_: Throwable) {}
                        try { audio.release() } catch (_: Throwable) {}
                        try { dsp.close() } catch (_: Throwable) {}
                        mainHandler.post { onReading(null) }
                    }
                }
            }
        }, "432-tuning-dsp-probe").apply { isDaemon = true }
        workerThread = worker
        worker.start()
        return true
    }

    fun stop() {
        val audio: AudioTrack?
        val worker: Thread?
        synchronized(this) {
            running = false
            audio = track
            worker = workerThread
        }
        // stop() unblocks a pending blocking AudioTrack.write() on supported devices.
        try { audio?.stop() } catch (_: Throwable) {}
        if (worker != null && worker !== Thread.currentThread()) {
            try { worker.join(1500) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
        }
        synchronized(this) {
            if (track === audio && audio != null && worker?.isAlive != true) {
                val dsp = engine
                track = null
                engine = null
                workerThread = null
                try { audio.release() } catch (_: Throwable) {}
                try { dsp?.close() } catch (_: Throwable) {}
            }
        }
        mainHandler.post { onReading(null) }
    }
}
