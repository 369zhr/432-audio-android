package com.example.audi432

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicInteger
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import rikka.shizuku.Shizuku

object ShizukuActivation {
    private const val REQUEST_CODE = 4320
    private var activeArgs: Shizuku.UserServiceArgs? = null
    private var activeConnection: ServiceConnection? = null
    private val connectionGeneration = AtomicInteger(0)

    var connectionStatus by mutableStateOf("尚未连接")
        private set
    var connectionReady by mutableStateOf(false)
        private set

    private val mainHandler = Handler(Looper.getMainLooper())
    private fun publish(
        status: String,
        onResult: (String) -> Unit,
        ready: Boolean = connectionReady,
        expectedGeneration: Int? = null
    ) {
        mainHandler.post {
            if (expectedGeneration == null || connectionGeneration.get() == expectedGeneration) {
                connectionStatus = status
                connectionReady = ready
                onResult(status)
            }
        }
    }

    /** Deliver UI-facing diagnostics on the main thread, including Binder worker callbacks. */
    private fun deliver(onResult: (String) -> Unit, message: String) {
        mainHandler.post { onResult(message) }
    }

    fun isServiceRunning(): Boolean = try { Shizuku.pingBinder() } catch (_: Throwable) { false }

    fun hasAppPermission(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun checkStatus(): String = try {
        if (!Shizuku.pingBinder()) "Shizuku 服务未运行"
        else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) "Shizuku 在线，但本应用尚未获授权"
        else "本应用已获授权；Shizuku UID=${Shizuku.getUid()}"
    } catch (t: Throwable) { "检测失败：${t.javaClass.simpleName}" }

    fun requestPermission() {
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(REQUEST_CODE)
        }
    }

    fun isIndependentChannelBound(): Boolean = activeConnection != null

    /** Connects a persistent Shell UserService for identity verification. It does not modify audio routing. */
    fun activate(context: Context, onResult: (String) -> Unit) {
        try {
            if (!Shizuku.pingBinder()) {
                publish("请先在 Shizuku 中启动服务", onResult, false)
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                requestPermission()
                publish("已请求 Shizuku 授权；允许后请再次点击连接", onResult, false)
                return
            }
            if (activeConnection != null) {
                if (connectionReady) {
                    publish("独立 Shell 通道已连接", onResult, true, connectionGeneration.get())
                } else {
                    // A previous Binder may have died while its unbind failed. The
                    // home control invokes activate() when not ready, so use that
                    // tap to retry cleanup instead of trapping the user in a no-op.
                    stopActivation(onResult)
                }
                return
            }
            val token = connectionGeneration.incrementAndGet()
            val args = Shizuku.UserServiceArgs(ComponentName(context, ActivationUserService::class.java))
                .processNameSuffix("432-audio-activation")
                .daemon(false)
                .tag("432-audio-activation")
                .version(3)
            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                    Thread {
                        try {
                            val service = IActivationService.Stub.asInterface(binder)
                            val result = service?.runDiagnostics() ?: "UserService Binder 无效"
                            publish("Shell 通道已连接并保持。$result", onResult, true, token)
                        } catch (t: Throwable) {
                            publish("Shell 通道调用失败：${t.message ?: t.javaClass.simpleName}", onResult, false, token)
                        }
                    }.start()
                }
                override fun onServiceDisconnected(name: ComponentName?) {
                    if (connectionGeneration.get() == token) {
                        // Invalidate callbacks from the old Binder, then release the
                        // binding so the user can make a clean reconnect attempt.
                        val disconnectedGeneration = connectionGeneration.incrementAndGet()
                        try {
                            Shizuku.unbindUserService(args, this, true)
                            activeArgs = null
                            activeConnection = null
                        } catch (_: Throwable) {
                            // Keep handles if unbinding fails so the user can retry.
                        }
                        publish(
                            "Shell 通道已断开；请检查 Shizuku 服务是否仍在运行",
                            onResult,
                            false,
                            disconnectedGeneration
                        )
                    }
                }
            }
            activeArgs = args
            activeConnection = connection
            Shizuku.bindUserService(args, connection)
            publish("正在连接独立 Shell 通道……", onResult, false, token)
        } catch (t: Throwable) {
            // Invalidate any Binder callback that may arrive after bindUserService failed.
            val failedGeneration = connectionGeneration.incrementAndGet()
            activeArgs = null
            activeConnection = null
            publish(
                "连接失败：${t.message ?: t.javaClass.simpleName}",
                onResult,
                false,
                failedGeneration
            )
        }
    }

    fun stopActivation(onResult: (String) -> Unit) {
        val args = activeArgs
        val connection = activeConnection
        if (args == null || connection == null) {
            publish("当前没有保持连接的独立通道", onResult, false)
            return
        }
        val stopGeneration = connectionGeneration.incrementAndGet()
        try {
            Shizuku.unbindUserService(args, connection, true)
            activeArgs = null
            activeConnection = null
            publish("已主动断开独立 Shell 通道", onResult, false, stopGeneration)
        } catch (t: Throwable) {
            // Keep the connection handles so the user can retry unbinding, but do not
            // claim that the channel is ready after an unsuccessful disconnect request.
            publish(
                "断开请求失败，连接状态待确认：${t.message ?: t.javaClass.simpleName}",
                onResult,
                false,
                stopGeneration
            )
        }
    }
    fun inspectAudioFramework(context: Context, onResult: (String) -> Unit) {
        try {
            if (!Shizuku.pingBinder()) {
                deliver(onResult, "Shizuku 未运行，无法读取系统音频诊断信息。")
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                requestPermission()
                deliver(onResult, "请先在 Shizuku 中允许本应用，再次读取诊断信息。")
                return
            }
            val args = Shizuku.UserServiceArgs(ComponentName(context, ActivationUserService::class.java))
                .processNameSuffix("432-audio-diagnostics")
                .daemon(false)
                .tag("432-audio-readonly-diagnostics")
                .version(3)
            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                    Thread {
                        try {
                            val service = IActivationService.Stub.asInterface(binder)
                            deliver(onResult, service?.runAudioDiagnostics() ?: "诊断服务 Binder 无效")
                        } catch (t: Throwable) {
                            deliver(onResult, "读取失败：${t.message ?: t.javaClass.simpleName}")
                        } finally {
                            try { Shizuku.unbindUserService(args, this, true) } catch (_: Throwable) { }
                        }
                    }.start()
                }
                override fun onServiceDisconnected(name: ComponentName?) {
                    deliver(onResult, "系统音频诊断服务已断开")
                }
            }
            Shizuku.bindUserService(args, connection)
            deliver(onResult, "正在读取系统音频链路……")
        } catch (t: Throwable) {
            deliver(onResult, "诊断启动失败：${t.message ?: t.javaClass.simpleName}")
        }
    }

}
