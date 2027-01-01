package com.example.audi432

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Observes only playback streams that Android permits this app to capture.
 * It never modifies, mutes, or reroutes another app's audio.
 */
class PlaybackCaptureService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var projection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    @Volatile private var recorder: AudioRecord? = null
    private val stopping = AtomicBoolean(true)
    private val generation = AtomicInteger(0)
    private var activeStartId: Int = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Compose-observed monitor state is always published on the main thread. */
    private fun publishMonitorState(snapshot: AudioMonitorSnapshot, session: Int? = null) {
        mainHandler.post {
            if (session == null || generation.get() == session) {
                AudioMonitorState.update(snapshot)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture(startId)
            return START_NOT_STICKY
        }
        if (captureJob?.isActive == true || projection != null) {
            // A duplicate start request does not replace the active capture session,
            // but its startId becomes the latest outstanding Service start request.
            activeStartId = startId
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        @Suppress("DEPRECATION")
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
        }
        if (resultCode == 0 || data == null) {
            publishMonitorState(AudioMonitorSnapshot(message = "缺少系统捕获授权"))
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (Build.VERSION.SDK_INT < 29) {
            publishMonitorState(AudioMonitorSnapshot(message = "系统播放音频捕获需要 Android 10 或更高版本"))
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val session = generation.incrementAndGet()
        activeStartId = startId
        stopping.set(false)
        createNotificationChannel()
        try {
            startAsForeground()
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mediaProjection = manager.getMediaProjection(resultCode, data)
                ?: error("MediaProjection 不可用")
            projection = mediaProjection
            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    if (generation.get() == session) stopCapture()
                }
            }
            projectionCallback = callback
            mediaProjection.registerCallback(callback, android.os.Handler(android.os.Looper.getMainLooper()))
            startCapture(mediaProjection, session)
        } catch (t: Throwable) {
            stopCapture(startId, "启动捕获失败：${t.message ?: t.javaClass.simpleName}")
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("432 Audio 正在监测音频")
            .setContentText("正在分析允许捕获的应用媒体音频")
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startCapture(mediaProjection: MediaProjection, session: Int) {
        val sampleRate = 48_000
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val config = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        require(minBuffer > 0) { "设备不支持所选 AudioRecord 格式" }

        val audioRecord = AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBuffer * 2, sampleRate / 2))
            .setAudioPlaybackCaptureConfig(config)
            .build()

        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release()
            error("AudioRecord 初始化失败")
        }

        recorder = audioRecord
        try {
            audioRecord.startRecording()
            check(audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                "AudioRecord 未进入录音状态"
            }
        } catch (t: Throwable) {
            if (recorder === audioRecord) recorder = null
            try { audioRecord.release() } catch (_: Throwable) {}
            throw t
        }

        val released = AtomicBoolean(false)
        fun releaseAudioRecord() {
            if (released.compareAndSet(false, true)) {
                try {
                    if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) audioRecord.stop()
                } catch (_: Throwable) {}
                try { audioRecord.release() } catch (_: Throwable) {}
                if (recorder === audioRecord) recorder = null
            }
        }

        publishMonitorState(
            AudioMonitorSnapshot(running = true, message = "正在捕获允许共享的媒体音频"), session
        )

        captureJob = scope.launch {
            val frame = ShortArray(4096)
            val peakTracker = SpectralPeakTracker()
            var frameIndex = 0
            var latestFundamental: FundamentalEstimate? = null
            var terminalMessage = "音频采集已结束"
            try {
                while (generation.get() == session && !stopping.get() &&
                    audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val count = audioRecord.read(frame, 0, frame.size, AudioRecord.READ_BLOCKING)
                    if (count > 0) {
                        val pcm = if (count == frame.size) frame.copyOf() else frame.copyOf(count)
                        val reading = FrequencyAnalyzer.dominantFrequency(pcm, sampleRate)
                        // YIN is substantially more expensive than FFT. Run it once per three
                        // capture frames and retain the last estimate between updates.
                        frameIndex++
                        if (frameIndex % 3 == 1) {
                            latestFundamental = FrequencyAnalyzer.estimateMonophonicFundamentalWithConfidence(pcm, sampleRate)
                        }
                        // Read the same shared target used by the Five-tone / Twelve-lü UI.
                        // This compares the captured strongest spectral peak, not a guaranteed fundamental.
                        val target = ToneSession.audioTargetPitch
                        val observedPeaks = reading?.spectralPeaks ?: emptyList()
                        val trackedPeaks = peakTracker.update(observedPeaks)
                        val harmonicGroup = HarmonicGrouping.estimate(observedPeaks)
                        val deviation = reading?.let {
                            TuningEngine.deviationCents(it.dominantFrequencyHz, target.frequencyHz)
                        }
                        if (generation.get() == session && !stopping.get()) {
                            publishMonitorState(
                                AudioMonitorSnapshot(
                                    running = true,
                                    inputFrequencyHz = reading?.dominantFrequencyHz,
                                    inputConfidence = reading?.confidence,
                                    fundamentalFrequencyHz = latestFundamental?.frequencyHz,
                                    periodicityConfidence = latestFundamental?.periodicityConfidence,
                                    spectrum = reading?.spectrum ?: emptyList(),
                                    spectralPeaks = observedPeaks,
                                    harmonicGroup = harmonicGroup,
                                    spectralTracks = trackedPeaks,
                                    targetPitchName = target.name,
                                    targetFrequencyHz = target.frequencyHz,
                                    deviationCents = deviation,
                                    analysisKind = if (reading == null) AudioAnalysisKind.NONE
                                        else AudioAnalysisKind.DOMINANT_SPECTRAL_PEAK,
                                    message = when {
                                        reading == null -> "已捕获音频，未检测到稳定频谱峰值"
                                        deviation == null -> "正在分析；当前目标 ${target.name} %.2f Hz".format(target.frequencyHz)
                                        else -> "主峰 %.2f Hz · 当前目标 %s %.2f Hz · 偏差 %+.1f 音分（主峰对照）"
                                            .format(reading.dominantFrequencyHz, target.name, target.frequencyHz, deviation)
                                    }
                                ), session
                            )
                        }
                    } else if (count < 0) {
                        terminalMessage = "音频读取错误：$count"
                        break
                    }
                }
            } catch (_: CancellationException) {
                // Expected during an explicit stop.
            } catch (t: Throwable) {
                terminalMessage = "监测中断：${t.message ?: t.javaClass.simpleName}"
            } finally {
                releaseAudioRecord()
                if (generation.get() == session && !stopping.get()) {
                    // Finish on the main thread so projection, foreground-service and
                    // Compose-observed state are cleaned up through one stop path.
                    mainHandler.post {
                        if (generation.get() == session && !stopping.get()) {
                            stopCapture(finalMessage = terminalMessage)
                        }
                    }
                }
            }
        }
        // Also release if cancellation happens before the coroutine body gets its first CPU slice.
        captureJob?.invokeOnCompletion { releaseAudioRecord() }
    }

    private fun stopCapture(
        requestedStartId: Int? = null,
        finalMessage: String = "已停止监测"
    ) {
        val stopId = requestedStartId ?: activeStartId
        if (!stopping.compareAndSet(false, true)) {
            if (stopId > 0) stopSelf(stopId)
            return
        }
        generation.incrementAndGet()
        val activeRecorder = recorder
        recorder = null
        // stop() unblocks the blocking read; the capture coroutine owns release() in finally.
        try { activeRecorder?.stop() } catch (_: Throwable) {}
        captureJob?.cancel()
        captureJob = null
        val activeProjection = projection
        val callback = projectionCallback
        projection = null
        projectionCallback = null
        if (activeProjection != null && callback != null) {
            try { activeProjection.unregisterCallback(callback) } catch (_: Throwable) {}
        }
        try { activeProjection?.stop() } catch (_: Throwable) {}
        publishMonitorState(AudioMonitorSnapshot(message = finalMessage))
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (stopId > 0) stopSelf(stopId) else stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, "432 Audio 音频监测", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopping.set(true)
        generation.incrementAndGet()
        val activeRecorder = recorder
        recorder = null
        // The coroutine releases its AudioRecord in finally after this unblocks read().
        try { activeRecorder?.stop() } catch (_: Throwable) {}
        captureJob?.cancel()
        captureJob = null
        val activeProjection = projection
        val callback = projectionCallback
        projection = null
        projectionCallback = null
        if (activeProjection != null && callback != null) {
            try { activeProjection.unregisterCallback(callback) } catch (_: Throwable) {}
        }
        try { activeProjection?.stop() } catch (_: Throwable) {}
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.audi432.START_CAPTURE"
        const val ACTION_STOP = "com.example.audi432.STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "audio_monitor"
        private const val NOTIFICATION_ID = 4321
    }
}
