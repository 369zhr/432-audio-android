package com.example.audi432

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

private data class ToneProfile(
    val name: String,
    val config: ToneConfig
)

/** Compatibility facade. All calculations live in TuningEngine. */
internal object TraditionalToneEngine {
    val l吕Names: List<String> get() = TuningEngine.luNames
    private fun mode(law: String) = if (law == "十二平均律") LawMode.EQUAL else LawMode.SANFEN
    fun ratios(law: String): List<Double> = TuningEngine.ratios(mode(law))
    fun frequency(law: String, huangzhongHz: Double, lüIndex: Int): Double =
        huangzhongHz * ratios(law)[lüIndex.coerceIn(0, 11)]
    fun nearestLueName(ratio: Double, law: String): String = TuningEngine.nearestLuName(ratio, mode(law))
    fun pentatonic(law: String, huangzhongHz: Double, gongIndex: Int): List<Pair<String, Double>> =
        TuningEngine.pentatonic(ToneConfig(mode(law), huangzhongHz.toFloat(), gongIndex)).map { it.name to it.frequencyHz }
    fun generationOrder(law: String, huangzhongHz: Double, gongIndex: Int): List<Pair<String, Double>> =
        TuningEngine.generationOrder(ToneConfig(mode(law), huangzhongHz.toFloat(), gongIndex)).map { it.name to it.frequencyHz }
}

@Composable
internal fun TraditionalMusicLab() {
    val context = androidx.compose.ui.platform.LocalContext.current
    ToneSession.initialize(context)
    val config = ToneSession.config
    var selectedHistoricalId by rememberSaveable { mutableStateOf<String?>(null) }
    val undo = remember { mutableStateListOf<ToneSessionSnapshot>() }
    var view by rememberSaveable { mutableStateOf("五音") }
    var showSave by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var editingProfileIndex by remember { mutableIntStateOf(-1) }
    val profiles = remember { mutableStateListOf<ToneProfile>().apply { addAll(loadToneProfiles(context)) } }
    BackHandler(enabled = selectedHistoricalId != null) { selectedHistoricalId = null }
    val lawName = config.law.title
    val lüRatios = remember(config.law) { TraditionalToneEngine.ratios(lawName) }
    val tones = remember(config) { TraditionalToneEngine.pentatonic(lawName, config.huangzhongHz.toDouble(), config.gongIndex) }
    fun rememberUndo(snapshot: ToneSessionSnapshot) {
        undo.add(snapshot)
        if (undo.size > 30) undo.removeAt(0)
    }
    fun change(next: ToneConfig) {
        val before = ToneSession.snapshot()
        ToneSession.updateConfig(context, next)
        if (before != ToneSession.snapshot()) rememberUndo(before)
    }
    fun resetLaw(law: LawMode) {
        val before = ToneSession.snapshot()
        ToneSession.resetForLaw(context, law)
        if (before != ToneSession.snapshot()) rememberUndo(before)
    }
    fun selectToneWithUndo(index: Int) {
        val before = ToneSession.snapshot()
        ToneSession.selectTone(context, index)
        if (before != ToneSession.snapshot()) rememberUndo(before)
    }
    fun selectLyuWithUndo(index: Int) {
        val before = ToneSession.snapshot()
        ToneSession.selectLyu(context, index)
        if (before != ToneSession.snapshot()) rememberUndo(before)
    }

    Card {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("中华音律 · 五音十二律", style = MaterialTheme.typography.headlineSmall)
            Text("从黄钟基准出发，观察十二律与宫商角徵羽的关系。这里的频率是可调实验基准下的理论值。", style = MaterialTheme.typography.bodyMedium)
            val activePitch = ToneSession.currentPitch
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("当前选中音律 · ${activePitch.name}", style = MaterialTheme.typography.titleMedium)
                        Text(if (ToneSession.pitchSelectionKind == PitchSelectionKind.TWELVE_LU) "十二律选音" else "五音选音",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Text("%.3f Hz".format(activePitch.frequencyHz), style = MaterialTheme.typography.headlineSmall)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LawMode.values().forEach { mode ->
                    val selected = config.law == mode
                    Card(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            resetLaw(mode)
                            ToneSession.setHistoricalScheme(
                                context,
                                if (mode == LawMode.SANFEN) HistoricalTuningCatalog.DEFAULT_SCHEME_ID
                                else "zhu_zaiyu_equal_temperament"
                            )
                        },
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

            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = { view = "历史律制"; selectedHistoricalId = null },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("历史律制", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("历代方案 · 可执行方案会切换计算，研究档案保留史料边界", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("›", style = MaterialTheme.typography.headlineMedium)
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("五音", "相生", "十二律").forEach { item ->
                    if (view == item) Button(onClick = { view = item }) { Text(item) }
                    else OutlinedButton(onClick = { view = item }) { Text(item) }
                }
            }
            if (view == "历史律制") {
                val rankedSchemes = HistoricalTuningCatalog.schemes.sortedBy {
                    when (it.recognition) {
                        HistoricalRecognition.FOUNDATIONAL -> 0
                        HistoricalRecognition.MAJOR -> 1
                        HistoricalRecognition.SPECIALIST -> 2
                        HistoricalRecognition.DEBATED -> 3
                        HistoricalRecognition.NEEDS_REVIEW -> 4
                    }
                }
                val detail = rankedSchemes.firstOrNull { it.id == selectedHistoricalId }
                if (detail != null) {
                    TextButton(onClick = { selectedHistoricalId = null }) { Text("‹ 返回历史律制列表") }
                    Text(detail.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text("${detail.period} · ${detail.representative ?: "传统基础方法"}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(detail.summary, style = MaterialTheme.typography.bodyLarge)
                    val isExecutable = detail.implementation == HistoricalImplementation.CALCULATION_CORE
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isExecutable) "已作为当前计算律制生效" else "已进入该历史方案的研究工作页")
                            Text(if (isExecutable)
                                "当前五音、十二律与频率显示将使用此方案的已接入计算核心。离开本页后仍会保留。"
                            else
                                "此方案已进入独立研究上下文并保留为当前选中档案；由于算法或实测数据尚未核验，当前频率不会伪装成该历史方案的计算结果。现行可执行计算仍为：${config.law.title}。",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text("实现状态：${when (detail.implementation) {
                        HistoricalImplementation.CALCULATION_CORE -> "可运行计算核心"
                        HistoricalImplementation.METADATA_ONLY -> "历史资料档案，算法待实现"
                        HistoricalImplementation.RESEARCH_ONLY -> "研究档案，等待实测数据"
                        HistoricalImplementation.NEEDS_VERIFICATION -> "史料与算法待核验"
                    }}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    detail.caveats.forEach { Text("研究边界：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text("当前工作参数", style = MaterialTheme.typography.titleMedium)
                    Text("计算律制：${config.law.title} · 黄钟基准：%.2f Hz · 宫位：${TraditionalToneEngine.l吕Names[config.gongIndex]}".format(config.huangzhongHz))
                    Text("方案信息", style = MaterialTheme.typography.titleMedium)
                    Text("方案类别：${when (detail.category) {
                        HistoricalSchemeCategory.FOUNDATIONAL_METHOD -> "基础生律方法"
                        HistoricalSchemeCategory.HISTORICAL_THEORY -> "历史律学理论"
                        HistoricalSchemeCategory.COURT_PRACTICE -> "宫廷制度与调律实践"
                        HistoricalSchemeCategory.MATHEMATICAL_TEMPERAMENT -> "数学律制"
                        HistoricalSchemeCategory.ARCHAEOLOGICAL_RECONSTRUCTION -> "考古复原研究"
                    }}")
                    Text("历史地位：${when (detail.recognition) {
                        HistoricalRecognition.FOUNDATIONAL -> "基础性 · 传统律学重要入口"
                        HistoricalRecognition.MAJOR -> "重要历史方案"
                        HistoricalRecognition.SPECIALIST -> "专业研究方案"
                        HistoricalRecognition.DEBATED -> "存在不同研究解释"
                        HistoricalRecognition.NEEDS_REVIEW -> "资料仍待复核"
                    }}")
                    Text("证据类型：${detail.evidenceTypes.joinToString("、") {
                        when (it) {
                            HistoricalEvidenceType.TRANSMITTED_TEXT -> "传世文献"
                            HistoricalEvidenceType.ARCHAEOLOGICAL_OBJECT -> "考古实物"
                            HistoricalEvidenceType.HISTORICAL_MEASUREMENT -> "历史测量"
                            HistoricalEvidenceType.MODERN_RESEARCH -> "现代研究"
                        }
                    }}")
                    Text("绝对音高规则：${when (detail.pitchPolicy) {
                        AbsolutePitchPolicy.RELATIVE_RATIOS_ONLY -> "仅依据相对律数，不指定绝对 Hz"
                        AbsolutePitchPolicy.HISTORICAL_MEASUREMENTS_REQUIRED -> "须引用历史测量或实物测音"
                        AbsolutePitchPolicy.USER_REFERENCE_REQUIRED -> "由用户指定现代实验基准"
                    }}")
                    Text("史料线索", style = MaterialTheme.typography.titleSmall)
                    detail.sourceNotes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    if (isExecutable) {
                        val detailTones = TraditionalToneEngine.pentatonic(
                            config.law.title, config.huangzhongHz.toDouble(), config.gongIndex
                        )
                        Text("当前可计算结果", style = MaterialTheme.typography.titleMedium)
                        Text("以下是所选计算核心在当前实验锚点下的推算值，不是古代实物的历史实测音高。", style = MaterialTheme.typography.bodySmall)
                        detailTones.forEach { (toneName, hz) ->
                            val ratio = hz / config.huangzhongHz
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$toneName · ${TraditionalToneEngine.nearestLueName(ratio, config.law.title)}")
                                Text("%.3f Hz".format(hz), fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Text("十二律频率", style = MaterialTheme.typography.titleSmall)
                        TraditionalToneEngine.l吕Names.forEachIndexed { index, lawName ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(lawName)
                                Text("%.3f Hz".format(TraditionalToneEngine.frequency(
                                    config.law.title, config.huangzhongHz.toDouble(), index
                                )))
                            }
                        }
                    } else {
                        Text("尚缺少的关键数据", style = MaterialTheme.typography.titleMedium)
                        Text("该档案目前不生成伪造频率。需要先核验原始文献版本、完整律数/计算规则，或可追溯的实物测音数据，再建立独立计算核心。", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { selectedHistoricalId = null }) { Text("返回方案选择") }
                } else {
                    Text("历史律制", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text("选择一套历史方案。已接入计算核心的方案会立即改变五音与十二律结果；其余方案仅打开研究档案，不会伪装成已经生效的算法。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    rankedSchemes.forEachIndexed { index, scheme ->
                        val active = ToneSession.activeHistoricalSchemeId == scheme.id
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                selectedHistoricalId = scheme.id
                                if (scheme.implementation == HistoricalImplementation.CALCULATION_CORE) {
                                    when (scheme.id) {
                                        HistoricalTuningCatalog.DEFAULT_SCHEME_ID -> {
                                            change(ToneConfig(LawMode.SANFEN))
                                            ToneSession.setHistoricalScheme(context, scheme.id)
                                        }
                                        "zhu_zaiyu_equal_temperament" -> {
                                            change(ToneConfig(LawMode.EQUAL))
                                            ToneSession.setHistoricalScheme(context, scheme.id)
                                        }
                                    }
                                }
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (active) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${index + 1}. ${scheme.name}", modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(if (active) "当前计算" else "查看档案 ›", color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                                Text("${scheme.period} · ${scheme.representative ?: "传统基础方法"}",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(scheme.summary, style = MaterialTheme.typography.bodyMedium)
                                Text(when (scheme.implementation) {
                                    HistoricalImplementation.CALCULATION_CORE -> "可运行计算 · 点击后立即生效"
                                    HistoricalImplementation.METADATA_ONLY -> "历史档案 · 研究工作页"
                                    HistoricalImplementation.RESEARCH_ONLY -> "考古研究 · 等待实测数据"
                                    HistoricalImplementation.NEEDS_VERIFICATION -> "待核验 · 暂不生成虚构频率"
                                }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text("排序依据：基础性与历史影响优先，其次为重要历史方案、专业研究与存在讨论的考古复原；不是伪造的精确评分。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (view == "十二律") {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    TraditionalToneEngine.l吕Names.forEachIndexed { index, name ->
                        val hz = TraditionalToneEngine.frequency(lawName, config.huangzhongHz.toDouble(), index)
                        val selected = ToneSession.pitchSelectionKind == PitchSelectionKind.TWELVE_LU && ToneSession.selectedLyuIndex == index
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { selectLyuWithUndo(index) },
                            colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}. $name", fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                Text("%.3f Hz".format(hz), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else {
                val shown = if (view == "相生") TraditionalToneEngine.generationOrder(lawName, config.huangzhongHz.toDouble(), config.gongIndex) else tones
                ToneCircle(view, shown.map { it.first }) { name ->
                    val index = listOf("宫", "商", "角", "徵", "羽").indexOf(name)
                    if (index >= 0) selectToneWithUndo(index)
                }
                shown.forEach { (name, hz) ->
                    val toneIndex = listOf("宫", "商", "角", "徵", "羽").indexOf(name)
                    val selected = ToneSession.pitchSelectionKind == PitchSelectionKind.FIVE_TONE && ToneSession.selectedToneIndex == toneIndex
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { if (toneIndex >= 0) selectToneWithUndo(toneIndex) },
                        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleMedium)
                                Text(TraditionalToneEngine.nearestLueName(hz / config.huangzhongHz, lawName) + "律位", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("%.3f Hz".format(hz), style = MaterialTheme.typography.bodyMedium)
                        }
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
                OutlinedButton(onClick = { if (undo.isNotEmpty()) ToneSession.restore(context, undo.removeAt(undo.lastIndex)) }, enabled = undo.isNotEmpty()) {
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
private fun ToneCircle(view: String, names: List<String>, onToneClick: (String) -> Unit) {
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
                ).clickable { onToneClick(name) },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private fun loadActiveToneConfig(context: Context): ToneConfig {
    val prefs = context.getSharedPreferences("tone_lab", Context.MODE_PRIVATE)
    return ToneConfig(
        if (prefs.getString("active_law", "SANFEN") == "EQUAL") LawMode.EQUAL else LawMode.SANFEN,
        prefs.getFloat("active_huangzhong_hz", 256f).coerceIn(220f, 440f),
        prefs.getInt("active_gong_index", 0).coerceIn(0, 11)
    )
}

private fun saveActiveToneConfig(context: Context, config: ToneConfig) {
    context.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).edit()
        .putString("active_law", config.law.name)
        .putFloat("active_huangzhong_hz", config.huangzhongHz)
        .putInt("active_gong_index", config.gongIndex)
        .apply()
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
