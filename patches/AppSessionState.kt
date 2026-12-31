package com.example.audi432

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Shared application-level music state. UI pages observe this state instead of owning copies. */
internal enum class LawMode(val title: String) {
    SANFEN("三分损益律"), EQUAL("十二平均律")
}

internal data class ToneConfig(
    val law: LawMode = LawMode.SANFEN,
    val huangzhongHz: Float = 256f,
    val gongIndex: Int = 0
)

internal object ToneSession {
    var config by mutableStateOf(ToneConfig())
        private set
    var selectedToneIndex by mutableIntStateOf(0)
        private set
    var activeHistoricalSchemeId by mutableStateOf(HistoricalTuningCatalog.DEFAULT_SCHEME_ID)
        private set

    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences("tone_lab", Context.MODE_PRIVATE)
        config = ToneConfig(
            law = runCatching { LawMode.valueOf(prefs.getString("active_law", "SANFEN") ?: "SANFEN") }
                .getOrDefault(LawMode.SANFEN),
            huangzhongHz = prefs.getFloat("active_huangzhong_hz", 256f).coerceIn(220f, 440f),
            gongIndex = prefs.getInt("active_gong_index", 0).coerceIn(0, 11)
        )
        selectedToneIndex = prefs.getInt("selected_tone_index", 0).coerceIn(0, 4)
        activeHistoricalSchemeId = prefs.getString(
            "active_historical_scheme", HistoricalTuningCatalog.DEFAULT_SCHEME_ID
        ) ?: HistoricalTuningCatalog.DEFAULT_SCHEME_ID
        initialized = true
    }

    fun updateConfig(context: Context, next: ToneConfig) {
        config = next
        context.applicationContext.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).edit()
            .putString("active_law", next.law.name)
            .putFloat("active_huangzhong_hz", next.huangzhongHz)
            .putInt("active_gong_index", next.gongIndex)
            .apply()
    }

    fun selectTone(context: Context, index: Int) {
        selectedToneIndex = index.coerceIn(0, 4)
        context.applicationContext.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).edit()
            .putInt("selected_tone_index", selectedToneIndex)
            .apply()
    }

    fun setHistoricalScheme(context: Context, id: String) {
        activeHistoricalSchemeId = id
        context.applicationContext.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).edit()
            .putString("active_historical_scheme", id)
            .apply()
    }
}
