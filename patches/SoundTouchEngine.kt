package com.example.audi432

/**
 * Streaming pitch shifter backed by SoundTouch 2.4.0 through JNI.
 * PCM processing order: SoundTouch pitch conversion, then the shared 16-band/PEQ chain.
 */
class SoundTouchEngine(
    sampleRate: Int = 48_000,
    channels: Int = 1,
    pitchRatio: Double = 432.0 / 440.0
) : AutoCloseable {
    private var handle: Long
    private val equalizer = EqualizerDsp(sampleRate, channels)

    init {
        require(sampleRate in 8_000..192_000)
        require(channels == 1 || channels == 2)
        require(pitchRatio.isFinite() && pitchRatio in 0.5..2.0)
        check(nativeAvailable) { "SoundTouch JNI 库未加载" }
        handle = nativeCreate(sampleRate, channels, pitchRatio)
        check(handle != 0L) { "SoundTouch 初始化失败" }
    }

    @Synchronized
    fun process(pcm16: ShortArray): ShortArray {
        check(handle != 0L) { "引擎已关闭" }
        return equalizer.process(nativeProcess(handle, pcm16), AudioDspSettings.current)
    }

    @Synchronized
    fun setPitchRatio(ratio: Double) {
        require(ratio.isFinite() && ratio in 0.5..2.0)
        check(handle != 0L) { "引擎已关闭" }
        nativeSetPitchRatio(handle, ratio)
    }

    @Synchronized
    fun flush(): ShortArray {
        check(handle != 0L) { "引擎已关闭" }
        return equalizer.process(nativeFlush(handle), AudioDspSettings.current)
    }

    @Synchronized
    fun clear() {
        check(handle != 0L) { "引擎已关闭" }
        nativeClear(handle)
        equalizer.reset()
    }

    @Synchronized
    override fun close() {
        if (handle != 0L) {
            nativeDestroy(handle)
            handle = 0L
            equalizer.reset()
        }
    }

    private external fun nativeCreate(sampleRate: Int, channels: Int, pitchRatio: Double): Long
    private external fun nativeProcess(handle: Long, input: ShortArray): ShortArray
    private external fun nativeSetPitchRatio(handle: Long, pitchRatio: Double)
    private external fun nativeFlush(handle: Long): ShortArray
    private external fun nativeClear(handle: Long)
    private external fun nativeDestroy(handle: Long)

    companion object {
        val nativeAvailable: Boolean = try {
            System.loadLibrary("soundtouch")
            System.loadLibrary("audi432_jni")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }
}
