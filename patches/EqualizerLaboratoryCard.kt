package com.example.audi432

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import kotlin.math.ln

@Composable
internal fun EqualizerLaboratoryCard() {
    val context = LocalContext.current
    var settings by remember(context) { mutableStateOf(AudioDspSettings.load(context)) }
    var peqExpanded by remember { mutableStateOf(false) }
    var globalEnabled by remember { mutableStateOf(false) }
    var globalStatus by remember { mutableStateOf("Session 0 EQ 实例尚未创建") }

    fun apply(next: EqSettings, updateDevice: Boolean = true) {
        settings = next.normalized()
        AudioDspSettings.update(settings)
        AudioDspSettings.save(context, settings)
        if (globalEnabled && updateDevice) {
            globalStatus = GlobalOutputEqualizer.enable(settings)
            globalEnabled = GlobalOutputEqualizer.isEnabled
        }
    }

    Card {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("16 段均衡器 · 参数均衡器", style = MaterialTheme.typography.titleLarge)
            Text(
                "16 段图示 EQ 与多点 PEQ 共用一套参数。应用内 PCM 变调链路会执行完整 EQ；设备级 Session 0 仅尝试系统 16 段 EQ。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("均衡器总开关", modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.enabled,
                    onCheckedChange = { apply(settings.copy(enabled = it)) }
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("前级增益", modifier = Modifier.weight(1f))
                Text("%+.1f dB".format(settings.preampDb))
            }
            Slider(
                value = settings.preampDb,
                onValueChange = { apply(settings.copy(preampDb = it), updateDevice = false) },
                onValueChangeFinished = {
                    if (globalEnabled) globalStatus = GlobalOutputEqualizer.enable(settings)
                },
                valueRange = -18f..12f
            )
            Text("16 段图示均衡", style = MaterialTheme.typography.titleMedium)
            repeat(4) { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(4) { column ->
                        val index = row * 4 + column
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                frequencyLabel(EqSettings.GRAPHIC_FREQUENCIES[index]),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = settings.graphicDb[index],
                                onValueChange = { value ->
                                    val bands = settings.graphicDb.toMutableList()
                                    bands[index] = value
                                    apply(settings.copy(graphicDb = bands), updateDevice = false)
                                },
                                onValueChangeFinished = {
                                    if (globalEnabled) globalStatus = GlobalOutputEqualizer.enable(settings)
                                },
                                valueRange = -12f..12f
                            )
                            Text("%+.1f".format(settings.graphicDb[index]), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { apply(EqSettings.FLAT) }) { Text("恢复平直") }
                OutlinedButton(onClick = {
                    apply(EqSettings.REFERENCE_APK_PROFILE)
                    peqExpanded = true
                }) { Text("载入参考 APK PEQ") }
            }
            Divider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("参数均衡器（PEQ）", style = MaterialTheme.typography.titleMedium)
                    Text(
                        settings.parametricBands.size.toString() + " 个滤波点 · Peak / Low Shelf / High Shelf",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(onClick = { peqExpanded = !peqExpanded }) {
                    Text(if (peqExpanded) "收起" else "编辑")
                }
            }
            if (peqExpanded) {
                settings.parametricBands.forEachIndexed { index, band ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = band.enabled,
                                    onCheckedChange = { enabled ->
                                        val next = settings.parametricBands.toMutableList()
                                        next[index] = band.copy(enabled = enabled)
                                        apply(settings.copy(parametricBands = next))
                                    }
                                )
                                Text("滤波点 " + (index + 1), modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    val next = settings.parametricBands.toMutableList().also { it.removeAt(index) }
                                    apply(settings.copy(parametricBands = next))
                                }) { Text("删除") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                EqFilterType.values().forEach { type ->
                                    if (band.type == type) Button(
                                        onClick = {
                                            val next = settings.parametricBands.toMutableList()
                                            next[index] = band.copy(type = type)
                                            apply(settings.copy(parametricBands = next))
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) { Text(filterTypeLabel(type)) }
                                    else OutlinedButton(
                                        onClick = {
                                            val next = settings.parametricBands.toMutableList()
                                            next[index] = band.copy(type = type)
                                            apply(settings.copy(parametricBands = next))
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) { Text(filterTypeLabel(type)) }
                                }
                            }
                            Text("频率：%.0f Hz".format(band.frequencyHz))
                            Slider(
                                value = ln(band.frequencyHz.toDouble()).toFloat(),
                                onValueChange = { value ->
                                    val next = settings.parametricBands.toMutableList()
                                    next[index] = band.copy(frequencyHz = kotlin.math.exp(value.toDouble()).toFloat())
                                    apply(settings.copy(parametricBands = next), updateDevice = false)
                                },
                                onValueChangeFinished = {
                                    if (globalEnabled) globalStatus = GlobalOutputEqualizer.enable(settings)
                                },
                                valueRange = ln(20.0).toFloat()..ln(20000.0).toFloat()
                            )
                            Text("增益：%+.1f dB".format(band.gainDb))
                            Slider(
                                value = band.gainDb,
                                onValueChange = { value ->
                                    val next = settings.parametricBands.toMutableList()
                                    next[index] = band.copy(gainDb = value)
                                    apply(settings.copy(parametricBands = next), updateDevice = false)
                                },
                                onValueChangeFinished = {
                                    if (globalEnabled) globalStatus = GlobalOutputEqualizer.enable(settings)
                                },
                                valueRange = -18f..18f
                            )
                            Text("Q 值：%.2f".format(band.q))
                            Slider(
                                value = band.q,
                                onValueChange = { value ->
                                    val next = settings.parametricBands.toMutableList()
                                    next[index] = band.copy(q = value)
                                    apply(settings.copy(parametricBands = next), updateDevice = false)
                                },
                                onValueChangeFinished = {
                                    if (globalEnabled) globalStatus = GlobalOutputEqualizer.enable(settings)
                                },
                                valueRange = 0.25f..12f
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (settings.parametricBands.size < 18) {
                            apply(settings.copy(parametricBands = settings.parametricBands +
                                ParametricEqBand(frequencyHz = 1000f, enabled = true)))
                        }
                    },
                    enabled = settings.parametricBands.size < 18
                ) { Text("添加 PEQ 滤波点") }
            }
            Divider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("尝试 Session 0 输出 EQ", style = MaterialTheme.typography.titleMedium)
                    Text("系统输出效果实例 · 16 段 DynamicsProcessing（覆盖范围待验证）",
                        style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = globalEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            globalStatus = GlobalOutputEqualizer.enable(settings)
                            globalEnabled = GlobalOutputEqualizer.isEnabled
                        } else {
                            GlobalOutputEqualizer.disable()
                            globalEnabled = false
                            globalStatus = "Session 0 EQ 实例已释放"
                        }
                    }
                )
            }
            Text(globalStatus, style = MaterialTheme.typography.bodySmall)
            Text(
                "Session 0 实例创建并启用，不等于系统已把它挂到全部输出设备，也不等于其他应用的声音经过此效果。PEQ 的中心频率/Q 只在本应用 PCM DSP 链路中完整执行；系统接口这里只能提交 16 段 EQ。最终仍需独立回采验证。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun frequencyLabel(hz: Float): String = when {
    hz >= 1000f -> "%.1fk".format(hz / 1000f)
    else -> hz.toInt().toString()
}

private fun filterTypeLabel(type: EqFilterType): String = when (type) {
    EqFilterType.PEAK -> "峰值"
    EqFilterType.LOW_SHELF -> "低搁架"
    EqFilterType.HIGH_SHELF -> "高搁架"
}
