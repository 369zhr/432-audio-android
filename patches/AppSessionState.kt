package com.example.audi432

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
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

internal data class ToneSessionSnapshot(
    val config: ToneConfig,
    val selectedToneIndex: Int,
    val selectedLyuIndex: Int,
    val pitchSelectionKind: PitchSelectionKind,
    val activeHistoricalSchemeId: String
)

/** One immutable audio-side view prevents pitch and ratio being read from different UI updates. */
internal data class AudioTuningTarget(
    val pitch: TuningPitch,
    val pitchRatio: Double
)

/** A user-owned preset. It is intentionally independent of the currently active law. */
internal data class ToneProfile(
    val name: String,
    val config: ToneConfig
)

internal object ToneProfileRules {
    fun normalize(profile: ToneProfile): ToneProfile? {
        val name = profile.name.trim()
        if (name.isEmpty()) return null
        val rawHz = profile.config.huangzhongHz
        val safeHz = if (rawHz.isFinite()) rawHz.coerceIn(220f, 440f) else 256f
        val safeConfig = profile.config.copy(
            huangzhongHz = safeHz,
            gongIndex = profile.config.gongIndex.coerceIn(0, 11)
        )
        return ToneProfile(name, safeConfig)
    }

    /** Renaming a preset must never replace its saved tuning with the currently active tuning. */
    fun rename(profile: ToneProfile, newName: String): ToneProfile? =
        normalize(profile.copy(name = newName))
}

internal object ToneSessionRules {
    /** Switching executable historical law preserves the user's absolute anchor and gong position. */
    fun configForHistoricalScheme(current: ToneConfig, schemeId: String): ToneConfig? {
        val law = when (schemeId) {
            HistoricalTuningCatalog.DEFAULT_SCHEME_ID -> LawMode.SANFEN
            "zhu_zaiyu_equal_temperament" -> LawMode.EQUAL
            else -> return null
        }
        val scheme = HistoricalTuningCatalog.findById(schemeId) ?: return null
        if (scheme.implementation != HistoricalImplementation.CALCULATION_CORE) return null
        return current.copy(law = law)
    }

    /** A law switch changes the calculation system, not the user's selected pitch identity. */
    fun stateForHistoricalScheme(current: ToneSessionSnapshot, schemeId: String): ToneSessionSnapshot? {
        val nextConfig = configForHistoricalScheme(current.config, schemeId) ?: return null
        return current.copy(config = nextConfig, activeHistoricalSchemeId = schemeId)
    }
}

internal object ToneSession {
    var config by mutableStateOf(ToneConfig())
        private set
    var selectedToneIndex by mutableIntStateOf(0)
        private set
    var selectedLyuIndex by mutableIntStateOf(0)
        private set
    var pitchSelectionKind by mutableStateOf(PitchSelectionKind.FIVE_TONE)
        private set

    val currentPitch: TuningPitch
        get() = TuningEngine.selectedPitch(config, pitchSelectionKind,
            if (pitchSelectionKind == PitchSelectionKind.FIVE_TONE) selectedToneIndex else selectedLyuIndex)
    var activeHistoricalSchemeId by mutableStateOf(HistoricalTuningCatalog.DEFAULT_SCHEME_ID)
        private set

    private val undoStack = mutableStateListOf<ToneSessionSnapshot>()
    val canUndo: Boolean get() = undoStack.isNotEmpty()

    @Volatile private var publishedSnapshot = ToneSessionSnapshot(
        ToneConfig(), 0, 0, PitchSelectionKind.FIVE_TONE, HistoricalTuningCatalog.DEFAULT_SCHEME_ID
    )

    /**
     * Read one volatile snapshot exactly once so an audio buffer never combines
     * the pitch from one selection with the ratio from a newer selection.
     */
    val audioTuningTarget: AudioTuningTarget
        get() {
            val state = publishedSnapshot
            return AudioTuningTarget(
                pitch = TuningEngine.selectedPitch(state),
                pitchRatio = TuningEngine.selectedPitchToA4Ratio(state)
            )
        }

    /** Compatibility accessors for existing UI and service callers. */
    val audioTargetPitch: TuningPitch get() = audioTuningTarget.pitch
    val audioPitchRatio: Double get() = audioTuningTarget.pitchRatio

    private fun publishSnapshot() { publishedSnapshot = snapshot() }

    private fun rememberUndo(snapshot: ToneSessionSnapshot) {
        undoStack.add(snapshot)
        if (undoStack.size > 30) undoStack.removeAt(0)
    }

    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences("tone_lab", Context.MODE_PRIVATE)
        val law = runCatching { LawMode.valueOf(prefs.getString("active_law", "SANFEN") ?: "SANFEN") }.getOrDefault(LawMode.SANFEN)
        val rawHz = prefs.getFloat("active_huangzhong_hz", 256f)
        val hz = if (rawHz.isFinite()) rawHz.coerceIn(220f, 440f) else 256f
        val gong = prefs.getInt("active_gong_index", 0).coerceIn(0, 11)
        config = ToneConfig(law, hz, gong)
        selectedToneIndex = prefs.getInt("selected_tone_index", 0).coerceIn(0, 4)
        selectedLyuIndex = prefs.getInt("selected_lyu_index", 0).coerceIn(0, 11)
        pitchSelectionKind = runCatching {
            PitchSelectionKind.valueOf(prefs.getString("pitch_selection_kind", "FIVE_TONE") ?: "FIVE_TONE")
        }.getOrDefault(PitchSelectionKind.FIVE_TONE)
        val savedSchemeId = prefs.getString("active_historical_scheme", null)
        val savedScheme = savedSchemeId?.let { HistoricalTuningCatalog.findById(it) }
        val savedSchemeLaw = when (savedSchemeId) {
            HistoricalTuningCatalog.DEFAULT_SCHEME_ID -> LawMode.SANFEN
            "zhu_zaiyu_equal_temperament" -> LawMode.EQUAL
            else -> null
        }
        activeHistoricalSchemeId = if (
            savedScheme != null &&
            savedScheme.implementation == HistoricalImplementation.CALCULATION_CORE &&
            savedSchemeLaw == law
        ) savedScheme.id else if (law == LawMode.SANFEN) {
            HistoricalTuningCatalog.DEFAULT_SCHEME_ID
        } else {
            "zhu_zaiyu_equal_temperament"
        }
        prefs.edit().putString("active_historical_scheme", activeHistoricalSchemeId).apply()
        initialized = true
        publishSnapshot()
    }

    fun snapshot(): ToneSessionSnapshot = ToneSessionSnapshot(
        config = config,
        selectedToneIndex = selectedToneIndex,
        selectedLyuIndex = selectedLyuIndex,
        pitchSelectionKind = pitchSelectionKind,
        activeHistoricalSchemeId = activeHistoricalSchemeId
    )

    fun restore(context: Context, snapshot: ToneSessionSnapshot) {
        applyConfig(context, snapshot.config)
        selectedToneIndex = snapshot.selectedToneIndex.coerceIn(0, 4)
        selectedLyuIndex = snapshot.selectedLyuIndex.coerceIn(0, 11)
        pitchSelectionKind = snapshot.pitchSelectionKind
        val restoredSchemeLaw = when (snapshot.activeHistoricalSchemeId) {
            HistoricalTuningCatalog.DEFAULT_SCHEME_ID -> LawMode.SANFEN
            "zhu_zaiyu_equal_temperament" -> LawMode.EQUAL
            else -> null
        }
        if (restoredSchemeLaw == snapshot.config.law) {
            activeHistoricalSchemeId = snapshot.activeHistoricalSchemeId
        }
        context.applicationContext.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).edit()
            .putString("active_historical_scheme", activeHistoricalSchemeId)
            .putInt("selected_tone_index", selectedToneIndex)
            .putInt("selected_lyu_index", selectedLyuIndex)
            .putString("pitch_selection_kind", pitchSelectionKind.name)
            .apply()
        publishSnapshot()
    }

    fun undoLast(context: Context) {
        if (undoStack.isNotEmpty()) restore(context, undoStack.removeAt(undoStack.lastIndex))
    }

    fun resetForLaw(context: Context, law: LawMode) {
        val before = snapshot()
        applyConfig(context, ToneConfig(law))
        selectedToneIndex = 0
        selectedLyuIndex = 0
        pitchSelectionKind = PitchSelectionKind.FIVE_TONE
        persistSelection(context)
        publishSnapshot()
        if (before != snapshot()) rememberUndo(before)
    }

    fun updateConfig(context: Context, next: ToneConfig) {
        val before = snapshot()
        applyConfig(context, next)
        publishSnapshot()
        if (before != snapshot()) rememberUndo(before)
    }

    private fun applyConfig(context: Context, next: ToneConfig) {
        val safeHz = if (next.huangzhongHz.isFinite()) next.huangzhongHz.coerceIn(220f, 440f) else 256f
        val safe = next.copy(huangzhongHz = safeHz, gongIndex = next.gongIndex.coerceIn(0, 11))
        config = safe
        activeHistoricalSchemeId = if (safe.law == LawMode.SANFEN) HistoricalTuningCatalog.DEFAULT_SCHEME_ID else "zhu_zaiyu_equal_temperament"
        context.applicationContext.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).edit()
            .putString("active_law", safe.law.name)
            .putFloat("active_huangzhong_hz", safe.huangzhongHz)
            .putInt("active_gong_index", safe.gongIndex)
            .putString("active_historical_scheme", activeHistoricalSchemeId)
            .apply()
    }

    private fun persistSelection(context: Context) {
        context.applicationContext.getSharedPreferences("tone_lab", Context.MODE_PRIVATE).edit()
            .putInt("selected_tone_index", selectedToneIndex)
            .putInt("selected_lyu_index", selectedLyuIndex)
            .putString("pitch_selection_kind", pitchSelectionKind.name)
            .apply()
    }
    fun selectTone(context: Context, index: Int) {
        val before = snapshot()
        selectedToneIndex = index.coerceIn(0, 4)
        pitchSelectionKind = PitchSelectionKind.FIVE_TONE
        persistSelection(context)
        publishSnapshot()
        if (before != snapshot()) rememberUndo(before)
    }

    fun selectLyu(context: Context, index: Int) {
        val before = snapshot()
        selectedLyuIndex = index.coerceIn(0, 11)
        pitchSelectionKind = PitchSelectionKind.TWELVE_LU
        persistSelection(context)
        publishSnapshot()
        if (before != snapshot()) rememberUndo(before)
    }

    fun activateHistoricalScheme(context: Context, id: String) {
        val scheme = HistoricalTuningCatalog.findById(id) ?: return
        if (scheme.implementation != HistoricalImplementation.CALCULATION_CORE) return
        val nextState = ToneSessionRules.stateForHistoricalScheme(snapshot(), id) ?: return
        val before = snapshot()
        applyConfig(context, nextState.config)
        selectedToneIndex = nextState.selectedToneIndex
        selectedLyuIndex = nextState.selectedLyuIndex
        pitchSelectionKind = nextState.pitchSelectionKind
        activeHistoricalSchemeId = nextState.activeHistoricalSchemeId
        persistSelection(context)
        publishSnapshot()
        if (before != snapshot()) rememberUndo(before)
    }
}
