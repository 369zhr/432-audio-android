package com.example.audi432

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import rikka.shizuku.Shizuku

object ShizukuActivation {
    private const val REQUEST_CODE = 4320
    private var activeArgs: Shizuku.UserServiceArgs? = null
    private var activeConnection: ServiceConnection? = null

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
                onResult("请先在 Shizuku 中启动服务")
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                requestPermission()
                onResult("已请求 Shizuku 授权；允许后请再次点击连接")
                return
            }
            if (activeConnection != null) {
                onResult("独立 Shell 通道已经保持连接")
                return
            }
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
                            onResult("Shell 通道已连接并保持。$result")
                        } catch (t: Throwable) {
                            onResult("Shell 通道调用失败：${t.message ?: t.javaClass.simpleName}")
                        }
                    }.start()
                }
                override fun onServiceDisconnected(name: ComponentName?) {
                    activeArgs = null
                    activeConnection = null
                    onResult("Shell 通道已断开；请检查 Shizuku 服务是否仍在运行")
                }
            }
            activeArgs = args
            activeConnection = connection
            Shizuku.bindUserService(args, connection)
            onResult("正在连接独立 Shell 通道……")
        } catch (t: Throwable) {
            activeArgs = null
            activeConnection = null
            onResult("连接失败：${t.message ?: t.javaClass.simpleName}")
        }
    }

    fun stopActivation(onResult: (String) -> Unit) {
        val args = activeArgs
        val connection = activeConnection
        if (args == null || connection == null) {
            onResult("当前没有保持连接的独立通道")
            return
        }
        try {
            Shizuku.unbindUserService(args, connection, true)
            activeArgs = null
            activeConnection = null
            onResult("已主动断开独立 Shell 通道")
        } catch (t: Throwable) {
            onResult("断开失败：${t.message ?: t.javaClass.simpleName}")
        }
    }
    fun inspectAudioFramework(context: Context, onResult: (String) -> Unit) {
        try {
            if (!Shizuku.pingBinder()) {
                onResult("Shizuku 未运行，无法读取系统音频诊断信息。")
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                requestPermission()
                onResult("请先在 Shizuku 中允许本应用，再次读取诊断信息。")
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
                            onResult(service?.runAudioDiagnostics() ?: "诊断服务 Binder 无效")
                        } catch (t: Throwable) {
                            onResult("读取失败：${t.message ?: t.javaClass.simpleName}")
                        } finally {
                            try { Shizuku.unbindUserService(args, this, true) } catch (_: Throwable) { }
                        }
                    }.start()
                }
                override fun onServiceDisconnected(name: ComponentName?) {
                    onResult("系统音频诊断服务已断开")
                }
            }
            Shizuku.bindUserService(args, connection)
            onResult("正在读取系统音频链路……")
        } catch (t: Throwable) {
            onResult("诊断启动失败：${t.message ?: t.javaClass.simpleName}")
        }
    }

}
