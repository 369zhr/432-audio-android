package com.example.audi432

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class LawMode(val title: String) {
    SANFEN("三分损益律"), EQUAL("十二平均律")
}

private data class ToneConfig(
    val law: LawMode = LawMode.SANFEN,
    val huangzhongHz: Float = 256f,
    val gongIndex: Int = 0
)

private data class ToneProfile(
    val name: String,
    val config: ToneConfig
)

/** Twelve-tone calculations. The 256 Hz Huangzhong value is an adjustable experiment anchor,
 * not a claim that historical Huangzhong had one universally agreed absolute frequency. */
internal object TraditionalToneEngine {
    val l吕Names = listOf("黄钟", "大吕", "太簇", "夹钟", "姑洗", "仲吕", "蕤宾", "林钟", "夷则", "南吕", "无射", "应钟")
    private val pentatonicRatios = listOf(1.0, 9.0 / 8.0, 81.0 / 64.0, 3.0 / 2.0, 27.0 / 16.0)
    private val generationRatios = listOf(1.0, 3.0 / 2.0, 9.0 / 8.0, 27.0 / 16.0, 81.0 / 64.0)
    private val generationNames = listOf("黄钟", "林钟", "太簇", "南吕", "姑洗", "应钟", "蕤宾", "大吕", "夷则", "夹钟", "无射", "仲吕")

    fun ratios(law: String): List<Double> {
        if (law == "十二平均律") return (0..11).map { 2.0.pow(it / 12.0) }
        fun octave(input: Double): Double {
            var value = input
            while (value >= 2.0) value /= 2.0
            while (value < 1.0) value *= 2.0
            return value
        }
        val generated = generationNames.mapIndexed { index, name ->
            name to octave(1.5.pow(index.toDouble()))
        }.toMap()
        return l吕Names.map { generated[it] ?: 1.0 }
    }

    fun frequency(law: String, huangzhongHz: Double, lüIndex: Int): Double =
        huangzhongHz * ratios(law)[lüIndex.coerceIn(0, 11)]

    private fun octaveRatio(input: Double): Double {
        var value = input
        while (value >= 2.0) value /= 2.0
        while (value < 1.0) value *= 2.0
        return value
    }

    fun nearestLueName(ratio: Double, law: String): String {
        val values = ratios(law)
        val index = values.indices.minByOrNull {
            kotlin.math.abs(1200.0 * ln(octaveRatio(ratio) / values[it]) / ln(2.0))
        } ?: 0
        return l吕Names[index]
    }

    fun pentatonic(law: String, huangzhongHz: Double, gongIndex: Int): List<Pair<String, Double>> {
        val base = ratios(law)[gongIndex.coerceIn(0, 11)]
        val names = listOf("宫", "商", "角", "徵", "羽")
        return names.mapIndexed { i, name ->
            val interval = if (law == "十二平均律") 2.0.pow(listOf(0, 2, 4, 7, 9)[i] / 12.0) else pentatonicRatios[i]
            val absolute = octaveRatio(base * interval)
            name to (huangzhongHz * absolute)
        }
    }

    fun generationOrder(law: String, huangzhongHz: Double, gongIndex: Int): List<Pair<String, Double>> {
        val base = ratios(law)[gongIndex.coerceIn(0, 11)]
        val names = listOf("宫", "徵", "商", "羽", "角")
        val intervals = if (law == "十二平均律") listOf(0, 7, 2, 9, 4).map { 2.0.pow(it / 12.0) } else generationRatios
        return names.mapIndexed { i, name -> name to (huangzhongHz * octaveRatio(base * intervals[i])) }
    }
}

@Composable
internal fun TraditionalMusicLab() {
    var config by remember { mutableStateOf(ToneConfig()) }
    val undo = remember { mutableStateListOf<ToneConfig>() }
    var view by remember { mutableStateOf("五音") }
    var showSave by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var editingProfileIndex by remember { mutableIntStateOf(-1) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val profiles = remember { mutableStateListOf<ToneProfile>().apply { addAll(loadToneProfiles(context)) } }
    val lawName = config.law.title
    val lüRatios = remember(config.law) { TraditionalToneEngine.ratios(lawName) }
    val tones = remember(config) { TraditionalToneEngine.pentatonic(lawName, config.huangzhongHz.toDouble(), config.gongIndex) }
    fun change(next: ToneConfig) {
        undo.add(config)
        if (undo.size > 30) undo.removeAt(0)
        config = next
    }

    Card {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("中华音律 · 五音十二律", style = MaterialTheme.typography.headlineSmall)
            Text("从黄钟基准出发，观察十二律与宫商角徵羽的关系。这里的频率是可调实验基准下的理论值。", style = MaterialTheme.typography.bodyMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LawMode.values().forEach { mode ->
                    val selected = config.law == mode
                    Card(
                        modifier = Modifier.weight(1f),
                        onClick = { change(ToneConfig(mode)) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(mode.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(if (mode == LawMode.SANFEN) "纯五度相生" else "八度十二等分",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(if (selected) "当前使用 · 点击重置" else "点击切换",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Text(
                if (config.law == LawMode.SANFEN)
                    "三分损益：以纯五度关系逐律相生，再作八度归一化。十二律循环存在音差，不会与十二平均律完全重合。"
                else
                    "十二平均律：将一个八度等分为十二个相等半音，每相邻两律的频率比均为 2^(1/12)。"
            , style = MaterialTheme.typography.bodySmall)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("黄钟基准", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("%.2f Hz".format(config.huangzhongHz), style = MaterialTheme.typography.titleMedium)
            }
            var sliderValue by remember(config.huangzhongHz) { mutableFloatStateOf(config.huangzhongHz) }
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = {
                    if (sliderValue != config.huangzhongHz) change(config.copy(huangzhongHz = sliderValue))
                },
                valueRange = 220f..440f
            )
            Text("这是可调的实验锚点，不代表古代黄钟存在唯一公认的现代绝对频率。", style = MaterialTheme.typography.bodySmall)

            Text("选择宫音所对应的律位", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TraditionalToneEngine.l吕Names.forEachIndexed { index, name ->
                    if (index == config.gongIndex) Button(onClick = { change(config.copy(gongIndex = index)) }) { Text(name) }
                    else OutlinedButton(onClick = { change(config.copy(gongIndex = index)) }) { Text(name) }
                }
            }
            Text("当前宫位：${TraditionalToneEngine.l吕Names[config.gongIndex]}", style = MaterialTheme.typography.bodySmall)
            Text("为什么频率会变？你指定了哪一律作为宫音，系统就以它为起点重新推算商、角、徵、羽；这就是旋宫。", style = MaterialTheme.typography.bodySmall)

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("五音", "相生", "十二律", "历史档案").forEach { item ->
                    if (view == item) Button(onClick = { view = item }) { Text(item) }
                    else OutlinedButton(onClick = { view = item }) { Text(item) }
                }
            }
            if (view == "历史档案") {
                Text("历代律制档案", style = MaterialTheme.typography.titleLarge)
                Text(
                    "按历史影响与学术地位分层展示。档案收录不代表算法已经复原；只有标注为“计算核心”的方案才会参与当前实时计算。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val rankedSchemes = HistoricalTuningCatalog.schemes.sortedBy {
                    when (it.recognition) {
                        HistoricalRecognition.FOUNDATIONAL -> 0
                        HistoricalRecognition.MAJOR -> 1
                        HistoricalRecognition.SPECIALIST -> 2
                        HistoricalRecognition.DEBATED -> 3
                        HistoricalRecognition.NEEDS_REVIEW -> 4
                    }
                }
                rankedSchemes.forEachIndexed { index, scheme ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (scheme.id == HistoricalTuningCatalog.DEFAULT_SCHEME_ID)
                                MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}. ${scheme.name}", modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                if (scheme.id == HistoricalTuningCatalog.DEFAULT_SCHEME_ID) {
                                    Text("默认入口", color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text("${scheme.period} · ${scheme.representative ?: "传统基础方法"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(scheme.summary, style = MaterialTheme.typography.bodyMedium)
                            val implementationLabel = when (scheme.implementation) {
                                HistoricalImplementation.CALCULATION_CORE -> "已接入基础计算核心"
                                HistoricalImplementation.METADATA_ONLY -> "历史档案 · 尚无计算实现"
                                HistoricalImplementation.RESEARCH_ONLY -> "研究档案 · 不生成虚构频率"
                                HistoricalImplementation.NEEDS_VERIFICATION -> "待史料与算法核验"
                            }
                            val recognitionLabel = when (scheme.recognition) {
                                HistoricalRecognition.FOUNDATIONAL -> "基础性影响"
                                HistoricalRecognition.MAJOR -> "重要历史方案"
                                HistoricalRecognition.SPECIALIST -> "专业研究方案"
                                HistoricalRecognition.DEBATED -> "学术解释存在讨论"
                                HistoricalRecognition.NEEDS_REVIEW -> "待进一步核验"
                            }
                            Text("$recognitionLabel · $implementationLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary)
                            Text("史料线索：${scheme.sourceNotes.joinToString("、")}",
                                style = MaterialTheme.typography.bodySmall)
                            scheme.caveats.forEach { note ->
                                Text("注意：$note", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Text(
                    "排序说明：优先展示基础性与广泛影响，再列重要历史方案、专业研究和存在争议的考古复原。此排序不是伪造的精确评分。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (view == "十二律") {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    TraditionalToneEngine.l吕Names.forEachIndexed { index, name ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${index + 1}. $name")
                            Text("%.3f Hz".format(TraditionalToneEngine.frequency(lawName, config.huangzhongHz.toDouble(), index)))
                        }
                    }
                }
            } else {
                val shown = if (view == "相生")
                    TraditionalToneEngine.generationOrder(lawName, config.huangzhongHz.toDouble(), config.gongIndex)
                else tones
                ToneCircle(view, shown.map { it.first })
                shown.forEach { (name, hz) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleMedium)
                            Text(TraditionalToneEngine.nearestLueName(hz / config.huangzhongHz, lawName) + "律位",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("%.3f Hz".format(hz), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    if (view == "相生") "相生路径：宫 → 徵 → 商 → 羽 → 角 → 宫"
                    else "音阶排列：宫 → 商 → 角 → 徵 → 羽",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showHelp = true }) { Text("使用说明") }
                OutlinedButton(onClick = { if (undo.isNotEmpty()) config = undo.removeAt(undo.lastIndex) }, enabled = undo.isNotEmpty()) {
                    Text("恢复上一步")
                }
                OutlinedButton(onClick = { editingProfileIndex = -1; profileName = ""; showSave = true }) { Text("保存个性方案") }
            }
            if (profiles.isNotEmpty()) {
                Divider()
                Text("我的个性方案", style = MaterialTheme.typography.titleMedium)
                profiles.forEachIndexed { index, profile ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(profile.name, style = MaterialTheme.typography.bodyLarge)
                            Text("${profile.config.law.title} · 黄钟 %.1f Hz · 宫位 %s".format(
                                profile.config.huangzhongHz, TraditionalToneEngine.l吕Names[profile.config.gongIndex]
                            ), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { change(profile.config) }) { Text("使用") }
                        TextButton(onClick = {
                            editingProfileIndex = index
                            profileName = profile.name
                            showSave = true
                        }) { Text("编辑") }
                        TextButton(onClick = {
                            profiles.removeAt(index)
                            saveToneProfiles(context, profiles)
                        }) { Text("删除") }
                    }
                }
            }
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("五音十二律 · 新手说明") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("五音：宫、商、角、徵、羽，是传统五声音阶的五个音级。")
                    Text("十二律：黄钟、大吕、太簇、夹钟、姑洗、仲吕、蕤宾、林钟、夷则、南吕、无射、应钟。")
                    Text("旋宫：选择哪一律作为宫音，其余四音就按当前律制重新推算，因此频率会改变。")
                    Text("三分损益律：按纯五度关系生律，十二律并非严格等距。")
                    Text("十二平均律：将一个八度平均分成十二份。朱载堉在明代对十二平均律作出了重要的精密数学研究。")
                    Text("黄钟基准频率：本软件计算绝对频率的实验起点，不代表古代黄钟只有一个公认的现代频率。")
                }
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("明白了") } }
        )
    }

    if (showSave) {
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text(if (editingProfileIndex >= 0) "编辑个性方案" else "保存个性方案") },
            text = {
                OutlinedTextField(value = profileName, onValueChange = { profileName = it }, label = { Text("方案名称") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = profileName.trim()
                    if (name.isNotEmpty()) {
                        val updated = ToneProfile(name, config)
                        if (editingProfileIndex >= 0 && editingProfileIndex < profiles.size) profiles[editingProfileIndex] = updated
                        else profiles.add(updated)
                        saveToneProfiles(context, profiles)
                        profileName = ""
                        editingProfileIndex = -1
                        showSave = false
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showSave = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun ToneCircle(view: String, names: List<String>) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(220.dp)) {
        val centerX = maxWidth / 2f
        val centerY = maxHeight / 2f
        val radius = minOf(maxWidth, maxHeight) * 0.34f
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.34f
            val points = names.indices.map { index ->
                val angle = -PI / 2.0 + 2.0 * PI * index / names.size
                Offset(center.x + cos(angle).toFloat() * r, center.y + sin(angle).toFloat() * r)
            }
            points.indices.forEach { i ->
                val next = if (view == "相生") (i + 1) % points.size else (i + 2) % points.size
                drawLine(if (view == "相生") Color(0xFFB17A3D) else Color(0xFFB7A58B),
                    points[i], points[next], strokeWidth = 2.5.dp.toPx())
            }
            points.forEachIndexed { index, point ->
                drawCircle(if (index == 0) Color(0xFFB17A3D) else Color(0xFF8A765F),
                    radius = 15.dp.toPx(), center = point)
            }
        }
        names.forEachIndexed { index, name ->
            val angle = -PI / 2.0 + 2.0 * PI * index / names.size
            Text(name,
                modifier = Modifier.offset(
                    x = centerX + radius * cos(angle).toFloat() - 13.dp,
                    y = centerY + radius * sin(angle).toFloat() - 13.dp
                ),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private fun loadToneProfiles(context: Context): List<ToneProfile> = try {
    val array = JSONArray(context.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).getString("profiles", "[]"))
    (0 until array.length()).map { i ->
        val item = array.getJSONObject(i)
        ToneProfile(
            item.getString("name"),
            ToneConfig(
                if (item.optString("law") == "EQUAL") LawMode.EQUAL else LawMode.SANFEN,
                item.optDouble("hz", 256.0).toFloat(),
                item.optInt("gong", 0).coerceIn(0, 11)
            )
        )
    }
} catch (_: Exception) { emptyList() }

private fun saveToneProfiles(context: Context, profiles: List<ToneProfile>) {
    val array = JSONArray()
    profiles.forEach { profile ->
        array.put(JSONObject().apply {
            put("name", profile.name)
            put("law", profile.config.law.name)
            put("hz", profile.config.huangzhongHz.toDouble())
            put("gong", profile.config.gongIndex)
        })
    }
    context.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).edit().putString("profiles", array.toString()).apply()
}
