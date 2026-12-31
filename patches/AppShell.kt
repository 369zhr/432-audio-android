package com.example.audi432

import androidx.compose.foundation.layout.*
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
internal fun AudioAppTheme(content: @Composable () -> Unit) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val lightColors = lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF34534A),
        onPrimary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFFDCE9DF),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF1E382F),
        secondary = androidx.compose.ui.graphics.Color(0xFF98764A),
        onSecondary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        tertiary = androidx.compose.ui.graphics.Color(0xFFA65345),
        background = androidx.compose.ui.graphics.Color(0xFFF5F1E8),
        surface = androidx.compose.ui.graphics.Color(0xFFFFFCF5),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFFEAE5D9),
        onSurface = androidx.compose.ui.graphics.Color(0xFF252B27),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF656B63),
        outline = androidx.compose.ui.graphics.Color(0xFFD4CDBF)
    )
    val darkColors = darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFFB5C9B9),
        onPrimary = androidx.compose.ui.graphics.Color(0xFF20352C),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFF293D35),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFDCE9DF),
        secondary = androidx.compose.ui.graphics.Color(0xFFD6B887),
        tertiary = androidx.compose.ui.graphics.Color(0xFFE2A095),
        background = androidx.compose.ui.graphics.Color(0xFF171D1A),
        surface = androidx.compose.ui.graphics.Color(0xFF222A26),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF303A34),
        onSurface = androidx.compose.ui.graphics.Color(0xFFE8E9DF),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFB9C0B5),
        outline = androidx.compose.ui.graphics.Color(0xFF4A554D)
    )
    MaterialTheme(colorScheme = if (dark) darkColors else lightColors, content = content)
}

@Composable
internal fun AudioAppShell(activity: MainActivity) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val labels = listOf("首页", "音律", "实验室", "我的")
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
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
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("从五音开始，认识声音的秩序", style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("从宫、商、角、徵、羽，到十二律与旋宫变化。你可以先探索传统律学，再进入实时声音实验。",
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                Button(onClick = onOpenTone) { Text("开始探索音律") }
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
    var shizukuStatus by remember { mutableStateOf("尚未检测") }
    var shellStatus by remember { mutableStateOf("尚未连接") }
    var report by remember { mutableStateOf("尚未读取") }
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("激活中心", style = MaterialTheme.typography.titleLarge)
            StatusLine("Shizuku 服务", shizukuStatus)
            StatusLine("独立 Shell 通道", shellStatus)
            Text("Shell 连接仅用于授权与诊断，不代表全局音频变调已启动。", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { shizukuStatus = ShizukuActivation.checkStatus() }) { Text("检测状态") }
                Button(onClick = { ShizukuActivation.activate(context) { shellStatus = it } }) { Text("连接 Shell") }
            }
            OutlinedButton(onClick = { ShizukuActivation.stopActivation { shellStatus = it } }) { Text("断开 Shell") }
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
