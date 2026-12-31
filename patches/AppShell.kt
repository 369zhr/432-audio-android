package com.example.audi432

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement

@Composable
internal fun AudioAppShell(activity: MainActivity) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val labels = listOf("首页", "音律", "实验室", "我的")
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)) {
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Text(
                                listOf("⌂", "♫", "〰", "◉")[index],
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        label = { Text(label) },
                        alwaysShowLabel = true
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                0 -> HomeLanding(
                    onOpenTone = { selectedTab = 1 },
                    onOpenLab = { selectedTab = 2 },
                    onOpenMine = { selectedTab = 3 }
                )
                1 -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) { TraditionalMusicLab() }
                2 -> AudioHome(activity)
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("我的", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    Text("连接管理、使用帮助与应用信息", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ActivationCenter()
                    WirelessDebuggingGuide()
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("关于中华音律实验室", style = MaterialTheme.typography.titleMedium)
                            Text("以传统律学为核心，结合现代声音分析与音频实验。理论计算、系统授权和实际音频处理分别验证。")
                            Text("当前版本为开发测试版；正式发布前还需完成隐私政策、签名、兼容性与真机回归测试。",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLanding(
    onOpenTone: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenMine: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("中华音律实验室", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text("探索传统音律，理解声音之美", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        JadeGlassPanel {
            Text("从五音开始，认识声音的秩序", style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text("从宫、商、角、徵、羽，到十二律与旋宫变化。你可以先探索传统律学，再进入实时声音实验。",
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Button(onClick = onOpenTone) { Text("开始探索音律") }
        }
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("系统音频处理", style = MaterialTheme.typography.titleMedium)
                    Text("尚未验证", color = MaterialTheme.colorScheme.tertiary,
                        style = MaterialTheme.typography.labelMedium)
                }
                Text("当前版本尚未证明能够对其他应用进行全局实时变调。可先进入实验室检查音频监测，再到激活中心查看授权状态。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onOpenLab) { Text("查看声音实验室") }
            }
        }
        Text("探索入口", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        HomeEntryCard("五音十二律", "两种生律体系、旋宫、五音关系图与个性方案", "♫", onOpenTone)
        HomeEntryCard("声音实验室", "实时频率、频谱与音频监测", "〰", onOpenLab)
        HomeEntryCard("激活与连接", "Shizuku、无线调试引导和权限状态", "◉", onOpenMine)
        Text("说明：全局音频处理能力取决于 Android 系统、来源应用的捕获策略和设备权限；连接成功不代表变调已经生效。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HomeEntryCard(title: String, description: String, symbol: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(symbol, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.secondary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActivationCenter() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var serviceStatus by remember { mutableStateOf("尚未检测") }
    var permissionStatus by remember { mutableStateOf("尚未检测") }
    var shellStatus by remember { mutableStateOf("尚未连接") }
    var report by remember { mutableStateOf("尚未读取") }
    fun refreshShizukuState() {
        val running = ShizukuActivation.isServiceRunning()
        serviceStatus = if (running) "正在运行" else "未运行"
        permissionStatus = when {
            !running -> "等待 Shizuku 服务"
            ShizukuActivation.hasAppPermission() -> "已授权"
            else -> "尚未授权"
        }
    }
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("激活中心", style = MaterialTheme.typography.titleLarge)
            StatusLine("Shizuku 服务", serviceStatus)
            StatusLine("本应用授权", permissionStatus)
            StatusLine("独立 Shell 通道", shellStatus)
            Text("Shell 连接仅用于授权与诊断，不代表全局音频变调已启动。无线调试配对由 Shizuku 官方流程完成。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { refreshShizukuState() }) { Text("刷新状态") }
                OutlinedButton(onClick = {
                    ShizukuActivation.requestPermission()
                    permissionStatus = "已发起授权请求；请在系统弹窗中允许"
                }) { Text("请求授权") }
            }
            Button(onClick = { ShizukuActivation.activate(context) { shellStatus = it } }) { Text("连接 Shell 通道") }
            OutlinedButton(onClick = { ShizukuActivation.stopActivation { shellStatus = it } }) { Text("主动断开") }
            OutlinedButton(onClick = {
                report = "正在读取……"
                ShizukuActivation.inspectAudioFramework(context) { report = it }
            }) { Text("读取系统音频诊断") }
            Text(report, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}


/** Restrained translucent jade surface for key brand moments; text remains high-contrast. */
@Composable
private fun JadeGlassPanel(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.58f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                    )
                ),
                shape = shape
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}
