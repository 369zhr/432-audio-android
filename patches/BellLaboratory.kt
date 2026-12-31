package com.example.audi432

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class BellResearchEntry(
    val name: String,
    val label: String,
    val note: String
)

@Composable
internal fun BellLaboratoryScreen() {
    var section by remember { mutableStateOf("编钟演奏") }
    var selected by remember { mutableIntStateOf(0) }
    val bells = listOf(
        BellResearchEntry("曾侯乙编钟 · 甬钟", "待核对实物编号", "不同钟体的尺寸、形制与音高需要逐件对应，不能用示意数据替代实测。"),
        BellResearchEntry("曾侯乙编钟 · 镈钟", "待核对实物编号", "保留独立档案，音高与音色数据以可靠采录和研究资料为准。"),
        BellResearchEntry("曾侯乙编钟 · 其他钟体", "待建立逐钟目录", "逐件登记正鼓音、侧鼓音、测量条件及来源。")
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("编钟实验室", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text("以真实编钟资料为依据，连接传统乐器、声学观察与五音十二律。",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("编钟演奏", "双音研究", "声音分析", "乐器档案").forEach {
                if (section == it) Button(onClick = { section = it }) { Text(it) }
                else OutlinedButton(onClick = { section = it }) { Text(it) }
            }
        }
        when (section) {
            "编钟演奏" -> {
                Text("选择钟体", style = MaterialTheme.typography.titleLarge)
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
                        Text("真实录音音源尚未完成授权与逐钟映射，当前不播放合成替代音。")
                        Text("演奏功能将在音源来源、授权范围、钟体编号和正侧鼓音映射核实后开放。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { section = "乐器档案" }) { Text("查看音源与资料要求") }
                    }
                }
            }
            "双音研究" -> {
                Text("一钟双音：正鼓音与侧鼓音", style = MaterialTheme.typography.titleLarge)
                Text("曾侯乙编钟部分钟体可在不同敲击部位呈现不同音高。两种发音需要分别采录、测量和标注，不能将最高频谱峰直接当作基频。")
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
                Text("分析图表将在真实录音接入后显示；当前不生成虚构频谱。",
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
internal fun AudioLaboratoryHome(activity: MainActivity) {
    var lab by remember { mutableStateOf("实时音频") }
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
