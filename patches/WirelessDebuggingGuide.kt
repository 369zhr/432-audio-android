package com.example.audi432

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun WirelessDebuggingGuide() {
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("无线调试启动", style = MaterialTheme.typography.titleLarge)
            Text("Android 11 及以上可通过无线调试在手机本机启动 Shizuku，不需要电脑。配对由 Shizuku 官方配对流程完成；通常只需配对一次，但每次重启手机后仍需重新启动 Shizuku 服务。")
            Text("操作步骤", style = MaterialTheme.typography.titleMedium)
            Text("1. 打开系统开发者选项，开启“无线调试”。")
            Text("2. 打开 Shizuku，选择“通过无线调试启动”。")
            Text("3. 在 Shizuku 中点“配对”，按系统弹出的配对码和端口完成配对。")
            Text("4. 配对成功后返回 Shizuku 首页，点击“启动”；再回到本软件检测授权状态。")
            Text("小米设备排错：若输入配对码后立即失败，检查 Shizuku 通知是否允许显示，并尝试将通知样式切换为 Android；若 Shell 权限受限，可检查开发者选项中的“USB 调试（安全设置）”。同时允许 Shizuku 在后台运行。\n\n注意：配对成功不等于本软件已获得 Shizuku 授权；服务启动、应用授权和音频处理可用性是不同状态。")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text("打开开发者选项") }
                OutlinedButton(onClick = {
                    val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                    if (launch != null) context.startActivity(launch)
                    else context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("打开 Shizuku") }
            }
        }
    }
}
