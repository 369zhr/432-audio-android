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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement

@Composable
internal fun AudioAppShell(activity: MainActivity) {
    val context = LocalContext.current
    ToneSession.initialize(context)
    val stateHolder = rememberSaveableStateHolder()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedLab by rememberSaveable { mutableStateOf("实时音频") }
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
            stateHolder.SaveableStateProvider(selectedTab) {
                when (selectedTab) {
                0 -> HomeLanding(
                    onOpenTone = { selectedTab = 1 },
                    onOpenLab = { selectedLab = "实时音频"; selectedTab = 2 },
                    onOpenBell = { selectedLab = "编钟实验室"; selectedTab = 2 },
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
                    ThemeAppearanceSettings()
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
}

@Composable
private fun HomeLanding(
    onOpenTone: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenBell: () -> Unit,
    onOpenMine: () -> Unit
) {
    JadeHomeScreen(onOpenTone, onOpenLab, onOpenBell, onOpenMine)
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
    var report by remember { mutableStateOf("尚未读取") }
    var effectReport by remember { mutableStateOf("尚未扫描") }
    fun refreshShizukuState() {
        val running = ShizukuActivation.isServiceRunning()
        serviceStatus = if (running) "正在运行" else "未运行"
        permissionStatus = when {
            !running -> "等待 Shizuku 服务"
            ShizukuActivation.hasAppPermission() -> "已授权"
            else -> "尚未授权"
        }
    }
    LaunchedEffect(Unit) { refreshShizukuState() }
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("激活中心", style = MaterialTheme.typography.titleLarge)
            StatusLine("Shizuku 服务", serviceStatus)
            StatusLine("本应用授权", permissionStatus)
            StatusLine("独立 Shell 通道", ShizukuActivation.connectionStatus)
            Text("Shell 连接仅用于授权与诊断，不代表全局音频变调已启动。无线调试配对由 Shizuku 官方流程完成。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { refreshShizukuState() }) { Text("刷新状态") }
                OutlinedButton(onClick = {
                    ShizukuActivation.requestPermission()
                    permissionStatus = "已发起授权请求；请在系统弹窗中允许"
                }) { Text("请求授权") }
            }
            Button(onClick = { ShizukuActivation.activate(context) { } }) { Text("连接 Shell 通道") }
            OutlinedButton(onClick = { ShizukuActivation.stopActivation { } }) { Text("主动断开") }
            OutlinedButton(onClick = {
                report = "正在读取……"
                ShizukuActivation.inspectAudioFramework(context) { report = it }
            }) { Text("读取系统音频诊断") }
            Text(report, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = {
                effectReport = GlobalAudioEffectInventory.scan()
            }) { Text("扫描系统音效与全局会话能力") }
            Text(effectReport, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

@Composable
private fun ThemeAppearanceSettings() {
    val controller = LocalJadeThemeController.current
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("外观主题", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "两套独立的青铜绿玉质主题。切换只改变视觉呈现，不会改变音律参数或音频处理状态。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = controller.mode == JadeThemeMode.LIQUID,
                    onClick = { controller.selectMode(JadeThemeMode.LIQUID) },
                    label = { Text("青铜绿液态玉") }
                )
                FilterChip(
                    selected = controller.mode == JadeThemeMode.SOLID,
                    onClick = { controller.selectMode(JadeThemeMode.SOLID) },
                    label = { Text("青铜绿玉石") }
                )
            }
            Text(
                if (controller.mode == JadeThemeMode.LIQUID)
                    "当前：青铜绿液态玉 · 温润半透明、内部流光与层次透光。"
                else
                    "当前：青铜绿玉石 · 沉稳凝实、天然石质纹理与克制的古铜细节。",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
