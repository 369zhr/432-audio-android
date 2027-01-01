package com.example.audi432

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class BellResearchEntry(
    val name: String,
    val label: String,
    val note: String
)

@Composable
internal fun BellLaboratoryScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    ToneSession.initialize(context)
    val globalConfig = ToneSession.config
    val globalPitch = ToneSession.currentPitch
    var section by remember { mutableStateOf("编钟演奏") }
    var selected by remember { mutableIntStateOf(0) }
    val bells = listOf(
        BellResearchEntry("可演奏钟体 · 目录占位 01", "64 口可演奏钟体之一 · 实物编号待核验", "当前为界面目录占位，不代表已完成馆藏编号、层位或钟体形制映射。"),
        BellResearchEntry("可演奏钟体 · 目录占位 02", "64 口可演奏钟体之一 · 实物编号待核验", "逐件建立钟体尺寸、铭文、形制、正鼓音与侧鼓音记录。"),
        BellResearchEntry("可演奏钟体 · 目录占位 03", "64 口可演奏钟体之一 · 实物编号待核验", "音高、音色和频谱数据必须关联真实采录样本及来源。")
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("编钟实验室", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text("以真实编钟资料为依据，连接传统乐器、声学观察与五音十二律。",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("当前全局音律基准", style = MaterialTheme.typography.titleMedium)
                Text("${globalConfig.law.title} · 黄钟锚点 %.2f Hz · 宫位 ${TuningEngine.luNames[globalConfig.gongIndex]}".format(globalConfig.huangzhongHz))
                Text(
                    "当前选中：${globalPitch.name} · %.3f Hz".format(globalPitch.frequencyHz),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    if (ToneSession.pitchSelectionKind == PitchSelectionKind.FIVE_TONE) "选音类型：五音"
                    else "选音类型：十二律",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "本页所有律制与目标音均读取全局音律状态；编钟实测音高仍须来自真实采录，不会用理论目标代替测量值。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("编钟演奏", "双音研究", "声音分析", "乐器档案").forEach {
                if (section == it) Button(onClick = { section = it }) { Text(it) }
                else OutlinedButton(onClick = { section = it }) { Text(it) }
            }
        }
        when (section) {
            "编钟演奏" -> {
                Text("选择钟体", style = MaterialTheme.typography.titleLarge)
                Text("公开资料记载的数字化采录覆盖 64 口可演奏钟体，正鼓音与侧鼓音共整理 613 条有效单音。下方仅为目录占位，尚未映射具体馆藏编号。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                bells.forEachIndexed { index, bell ->
                    Card(
                        Modifier.fillMaxWidth().clickable { selected = index },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected == index) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(bell.name, fontWeight = FontWeight.SemiBold)
                            Text(bell.label, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary)
                            Text(bell.note, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("音源状态", style = MaterialTheme.typography.titleMedium)
                        Text("已有公开项目资料证明相关复制件音源曾被系统采录；但本项目尚未取得可再分发的原始音频文件及授权，也未完成逐钟映射，因此当前不播放合成替代音。")
                        Text("演奏功能将在音源来源、授权范围、钟体编号和正侧鼓音映射核实后开放。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { section = "乐器档案" }) { Text("查看音源与资料要求") }
                    }
                }
            }
            "双音研究" -> {
                Text("一钟双音：正鼓音与侧鼓音", style = MaterialTheme.typography.titleLarge)
                Text("曾侯乙编钟部分钟体可在不同敲击部位呈现不同音高。公开采录资料涵盖正鼓音与侧鼓音；两种发音需要分别采录、测量和标注，不能将最高频谱峰直接当作基频。")
                listOf(
                    "正鼓音" to "记录敲击区域、稳定音高、衰减与泛音结构。",
                    "侧鼓音" to "独立记录另一敲击区域的音高与频谱，不从正鼓音推算。",
                    "双音对照" to "在同一钟体档案下比较两组实测数据，并注明测量设备与环境。"
                ).forEach { (title, body) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(body, style = MaterialTheme.typography.bodyMedium)
                            Text("数据状态：待接入经核验的实测音源", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            "声音分析" -> {
                Text("编钟声学分析", style = MaterialTheme.typography.titleLarge)
                listOf(
                    "基频识别" to "结合时域周期、频谱峰与听觉验证，避免把强泛音误判为基频。",
                    "泛音结构" to "展示各显著频率成分及其相对强度、衰减变化。",
                    "音高随时间" to "跟踪敲击后的音高稳定性和衰减过程。",
                    "五音与十二律映射" to "将实测值与所选律制比较，保留偏差，不强行归类。"
                ).forEach { (title, body) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                BellSoundTestPanel()
                Text("分析图表将在真实录音接入后显示；以下测试音是标准合成信号，不是曾侯乙编钟录音。",
                    color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
            }
            else -> {
                Text("传统乐器档案", style = MaterialTheme.typography.titleLarge)
                listOf(
                    "曾侯乙编钟" to "战国早期重要青铜编钟实物，需逐件建立钟体、铭文、形制、音高与声学资料档案。",
                    "编钟声学资料" to "记录采录机构、音源许可、采样规格、敲击位置、录音环境和数据处理过程。",
                    "史料与研究" to "区分考古实物记录、历史文献、现代复制件测量与学术推断。"
                ).forEach { (title, body) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text("后续音源优先采用许可清晰的博物馆、学术机构或自行合法采录资料。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

@Composable
internal fun AudioLaboratoryHome(activity: MainActivity, initialLab: String = "实时音频") {
    var lab by rememberSaveable(initialLab) { mutableStateOf(initialLab) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (lab == "实时音频") Button(onClick = { lab = "实时音频" }, modifier = Modifier.weight(1f)) { Text("实时音频") }
            else OutlinedButton(onClick = { lab = "实时音频" }, modifier = Modifier.weight(1f)) { Text("实时音频") }
            if (lab == "编钟实验室") Button(onClick = { lab = "编钟实验室" }, modifier = Modifier.weight(1f)) { Text("编钟实验室") }
            else OutlinedButton(onClick = { lab = "编钟实验室" }, modifier = Modifier.weight(1f)) { Text("编钟实验室") }
        }
        if (lab == "实时音频") AudioHome(activity) else BellLaboratoryScreen()
    }
}

@Composable
private fun BellSoundTestPanel() {
    var baseHz by remember { mutableDoubleStateOf(ToneSession.currentPitch.frequencyHz) }
    var harmonicMode by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(false) }
    val playbackScope = rememberCoroutineScope()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("标准谐波测试音", style = MaterialTheme.typography.titleLarge)
            Text("用于检查扬声器、耳机、频率检测与谐波显示。选择基频后播放；可切换纯基音或谐波叠加。")
            Text("基频：%.3f Hz".format(baseHz), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(256.0, 432.0, 440.0, 528.0).forEach { hz ->
                    if (kotlin.math.abs(baseHz - hz) < 0.0001) Button(onClick = { baseHz = hz }) { Text("%.0f".format(hz)) }
                    else OutlinedButton(onClick = { baseHz = hz }) { Text("%.0f".format(hz)) }
                }
            }
            OutlinedButton(onClick = { baseHz = ToneSession.currentPitch.frequencyHz }) {
                Text("同步当前全局选音（%.3f Hz）".format(ToneSession.currentPitch.frequencyHz))
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = harmonicMode, onCheckedChange = { harmonicMode = it })
                Text("叠加标准谐波（1f、2f、3f、4f、5f）")
            }
            Text(if (harmonicMode) "理论成分：${baseHz}, ${baseHz*2}, ${baseHz*3}, ${baseHz*4}, ${baseHz*5} Hz"
                else "理论成分：${baseHz} Hz（纯基音）",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                playing = true
                playbackScope.launch {
                    try {
                        playReferenceSignal(baseHz.toDouble(), harmonicMode)
                    } finally {
                        playing = false
                    }
                }
            }, enabled = !playing) { Text(if (playing) "正在播放…" else "播放测试音（2 秒）") }
            Text("这是应用内合成测试音，不是全局变调输出，也不是编钟录音。请先调低音量；频谱峰值可能因扬声器响应、房间反射和检测窗函数而有差异。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private suspend fun playReferenceSignal(frequency: Double, includeHarmonics: Boolean) =
    withContext(Dispatchers.IO) {
        val sampleRate = 44100
        val durationSeconds = 2
        val count = sampleRate * durationSeconds
        val pcm = ShortArray(count)
        val amplitudes = if (includeHarmonics) doubleArrayOf(1.0, 0.48, 0.28, 0.18, 0.12)
            else doubleArrayOf(1.0)
        for (i in 0 until count) {
            if (i % 4096 == 0) currentCoroutineContext().ensureActive()
            val t = i.toDouble() / sampleRate
            val attack = (i.toDouble() / (sampleRate * 0.025)).coerceAtMost(1.0)
            val release = exp(-t / 3.2)
            var sample = 0.0
            amplitudes.forEachIndexed { index, amp ->
                sample += amp * sin(2.0 * PI * frequency * (index + 1) * t)
            }
            val normalized = (sample / amplitudes.sum()) * attack * release * 0.72
            pcm[i] = (normalized * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC).build()
        try {
            currentCoroutineContext().ensureActive()
            val written = track.write(pcm, 0, pcm.size)
            check(written == pcm.size) { "测试音数据未完整写入音频轨道" }
            track.play()
            while (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                currentCoroutineContext().ensureActive()
                Thread.sleep(20L)
            }
        } finally {
            try { if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop() } catch (_: Exception) {}
            track.release()
        }
    }
