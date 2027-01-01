package com.example.audi432

/**
 * Historical tuning archive metadata.
 *
 * This catalog deliberately separates historical descriptions from executable
 * tuning algorithms and absolute pitch references. An archive entry marked
 * METADATA_ONLY must never be used to fabricate live frequencies or playback.
 */
internal enum class HistoricalSchemeCategory {
    FOUNDATIONAL_METHOD,
    HISTORICAL_THEORY,
    COURT_PRACTICE,
    MATHEMATICAL_TEMPERAMENT,
    ARCHAEOLOGICAL_RECONSTRUCTION
}

internal enum class HistoricalEvidenceType {
    TRANSMITTED_TEXT,
    ARCHAEOLOGICAL_OBJECT,
    HISTORICAL_MEASUREMENT,
    MODERN_RESEARCH
}

internal enum class HistoricalRecognition {
    FOUNDATIONAL,
    MAJOR,
    SPECIALIST,
    DEBATED,
    NEEDS_REVIEW
}

internal enum class HistoricalImplementation {
    CALCULATION_CORE,
    METADATA_ONLY,
    RESEARCH_ONLY,
    NEEDS_VERIFICATION
}

internal enum class AbsolutePitchPolicy {
    RELATIVE_RATIOS_ONLY,
    HISTORICAL_MEASUREMENTS_REQUIRED,
    USER_REFERENCE_REQUIRED
}

internal data class HistoricalTuningScheme(
    val id: String,
    val name: String,
    val period: String,
    val representative: String?,
    val category: HistoricalSchemeCategory,
    val summary: String,
    val recognition: HistoricalRecognition,
    val evidenceTypes: Set<HistoricalEvidenceType>,
    val implementation: HistoricalImplementation,
    val pitchPolicy: AbsolutePitchPolicy,
    val sourceNotes: List<String>,
    val caveats: List<String> = emptyList()
)

internal object HistoricalTuningCatalog {
    const val DEFAULT_SCHEME_ID = "sanfen_twelve_lu"

    val schemes: List<HistoricalTuningScheme> = listOf(
        HistoricalTuningScheme(
            id = DEFAULT_SCHEME_ID,
            name = "三分损益十二律",
            period = "先秦以来",
            representative = null,
            category = HistoricalSchemeCategory.FOUNDATIONAL_METHOD,
            summary = "以三分损益法生成十二律，是学习传统五声与十二律关系的基础入口。",
            recognition = HistoricalRecognition.FOUNDATIONAL,
            evidenceTypes = setOf(HistoricalEvidenceType.TRANSMITTED_TEXT, HistoricalEvidenceType.MODERN_RESEARCH),
            implementation = HistoricalImplementation.CALCULATION_CORE,
            pitchPolicy = AbsolutePitchPolicy.USER_REFERENCE_REQUIRED,
            sourceNotes = listOf("《管子·地员篇》", "《吕氏春秋·音律篇》"),
            caveats = listOf("三分损益规定相对律数，不规定贯穿历史的唯一黄钟绝对频率。")
        ),
        HistoricalTuningScheme(
            id = "jing_fang_sixty_lu",
            name = "京房六十律",
            period = "西汉",
            representative = "京房",
            category = HistoricalSchemeCategory.HISTORICAL_THEORY,
            summary = "在三分损益推演基础上扩展律数，体现对律制循环与音差问题的探索。",
            recognition = HistoricalRecognition.MAJOR,
            evidenceTypes = setOf(HistoricalEvidenceType.TRANSMITTED_TEXT, HistoricalEvidenceType.MODERN_RESEARCH),
            implementation = HistoricalImplementation.NEEDS_VERIFICATION,
            pitchPolicy = AbsolutePitchPolicy.RELATIVE_RATIOS_ONLY,
            sourceNotes = listOf("汉代律学文献记载", "后世律学史研究"),
            caveats = listOf("必须核对六十律推演次序、命名和归一化规则后才能启用计算。")
        ),
        HistoricalTuningScheme(
            id = "he_chengtian_new_law",
            name = "何承天新律",
            period = "南北朝",
            representative = "何承天",
            category = HistoricalSchemeCategory.HISTORICAL_THEORY,
            summary = "以等差修正思路处理传统十二律循环中的音差问题。",
            recognition = HistoricalRecognition.MAJOR,
            evidenceTypes = setOf(HistoricalEvidenceType.TRANSMITTED_TEXT, HistoricalEvidenceType.MODERN_RESEARCH),
            implementation = HistoricalImplementation.NEEDS_VERIFICATION,
            pitchPolicy = AbsolutePitchPolicy.RELATIVE_RATIOS_ONLY,
            sourceNotes = listOf("《宋书·律历志》相关记载"),
            caveats = listOf("修正量、律数与实际音高必须依据具体文献版本复核。")
        ),
        HistoricalTuningScheme(
            id = "qian_le_zhi_360",
            name = "钱乐之三百六十律",
            period = "南朝",
            representative = "钱乐之",
            category = HistoricalSchemeCategory.HISTORICAL_THEORY,
            summary = "进一步扩展律数的历史理论方案。",
            recognition = HistoricalRecognition.SPECIALIST,
            evidenceTypes = setOf(HistoricalEvidenceType.TRANSMITTED_TEXT, HistoricalEvidenceType.MODERN_RESEARCH),
            implementation = HistoricalImplementation.NEEDS_VERIFICATION,
            pitchPolicy = AbsolutePitchPolicy.RELATIVE_RATIOS_ONLY,
            sourceNotes = listOf("南朝律学史料及现代研究"),
            caveats = listOf("收录为历史档案，不表示首版已经具备可运行的三百六十律算法。")
        ),
        HistoricalTuningScheme(
            id = "wang_pu_lu_zhun",
            name = "王朴律准",
            period = "五代",
            representative = "王朴",
            category = HistoricalSchemeCategory.COURT_PRACTICE,
            summary = "与五代宫廷音乐制度、律准和调律实践相关的历史方案。",
            recognition = HistoricalRecognition.MAJOR,
            evidenceTypes = setOf(HistoricalEvidenceType.TRANSMITTED_TEXT, HistoricalEvidenceType.MODERN_RESEARCH),
            implementation = HistoricalImplementation.METADATA_ONLY,
            pitchPolicy = AbsolutePitchPolicy.HISTORICAL_MEASUREMENTS_REQUIRED,
            sourceNotes = listOf("五代及宋代乐志相关记载"),
            caveats = listOf("不得将历史律准实践简单等同于一套通用抽象算法。")
        ),
        HistoricalTuningScheme(
            id = "song_dasheng_yue",
            name = "宋代大晟乐律",
            period = "北宋",
            representative = "徽宗朝相关乐官与律学家",
            category = HistoricalSchemeCategory.COURT_PRACTICE,
            summary = "北宋宫廷雅乐制度中的改律与标准音高实践，需按具体版本分别建档。",
            recognition = HistoricalRecognition.MAJOR,
            evidenceTypes = setOf(HistoricalEvidenceType.TRANSMITTED_TEXT, HistoricalEvidenceType.MODERN_RESEARCH),
            implementation = HistoricalImplementation.METADATA_ONLY,
            pitchPolicy = AbsolutePitchPolicy.HISTORICAL_MEASUREMENTS_REQUIRED,
            sourceNotes = listOf("《宋史·乐志》及相关律学研究"),
            caveats = listOf("不可把宋代多次改律压缩成一个没有版本差异的固定参数集。")
        ),
        HistoricalTuningScheme(
            id = "zhu_zaiyu_equal_temperament",
            name = "朱载堉十二平均律（新法密率）",
            period = "明代",
            representative = "朱载堉",
            category = HistoricalSchemeCategory.MATHEMATICAL_TEMPERAMENT,
            summary = "以等比关系将八度分为十二个相等半音的精密数学方案。",
            recognition = HistoricalRecognition.FOUNDATIONAL,
            evidenceTypes = setOf(HistoricalEvidenceType.TRANSMITTED_TEXT, HistoricalEvidenceType.MODERN_RESEARCH),
            implementation = HistoricalImplementation.CALCULATION_CORE,
            pitchPolicy = AbsolutePitchPolicy.USER_REFERENCE_REQUIRED,
            sourceNotes = listOf("《律吕精义》"),
            caveats = listOf("现代常用十二平均律不能反向代表所有历史时期的实际音乐音高。")
        ),
        HistoricalTuningScheme(
            id = "kangxi_luluzhengyi",
            name = "康熙《律吕正义》",
            period = "清代",
            representative = "康熙朝律学编纂体系",
            category = HistoricalSchemeCategory.COURT_PRACTICE,
            summary = "清代律学、律管和宫廷标准音高的重要档案。",
            recognition = HistoricalRecognition.MAJOR,
            evidenceTypes = setOf(
                HistoricalEvidenceType.TRANSMITTED_TEXT,
                HistoricalEvidenceType.HISTORICAL_MEASUREMENT,
                HistoricalEvidenceType.MODERN_RESEARCH
            ),
            implementation = HistoricalImplementation.NEEDS_VERIFICATION,
            pitchPolicy = AbsolutePitchPolicy.HISTORICAL_MEASUREMENTS_REQUIRED,
            sourceNotes = listOf("《律吕正义》", "清代律管实物与现代测量研究"),
            caveats = listOf("理论律数、律管尺寸、实物测音与八度换算必须分别保存。")
        ),
        HistoricalTuningScheme(
            id = "zenghouyi_bells_research",
            name = "曾侯乙编钟复合律制研究",
            period = "战国",
            representative = "曾侯乙墓编钟及相关研究者",
            category = HistoricalSchemeCategory.ARCHAEOLOGICAL_RECONSTRUCTION,
            summary = "依据编钟实物、铭文和测音数据形成的考古音律研究档案。",
            recognition = HistoricalRecognition.DEBATED,
            evidenceTypes = setOf(
                HistoricalEvidenceType.ARCHAEOLOGICAL_OBJECT,
                HistoricalEvidenceType.HISTORICAL_MEASUREMENT,
                HistoricalEvidenceType.MODERN_RESEARCH
            ),
            implementation = HistoricalImplementation.RESEARCH_ONLY,
            pitchPolicy = AbsolutePitchPolicy.HISTORICAL_MEASUREMENTS_REQUIRED,
            sourceNotes = listOf("曾侯乙墓编钟实物、铭文与测音研究"),
            caveats = listOf("复合律制属于研究解释之一；必须保留测量数据和不同学术解释，不预设唯一结论。")
        )
    )

    /**
     * Stable display order by broad historical/academic standing.
     * This is a navigation heuristic, not a measured consensus or universal ranking.
     * Ties preserve the catalog's curated chronology.
     */
    fun displayOrder(): List<HistoricalTuningScheme> = schemes.sortedBy {
        when (it.recognition) {
            HistoricalRecognition.FOUNDATIONAL -> 0
            HistoricalRecognition.MAJOR -> 1
            HistoricalRecognition.SPECIALIST -> 2
            HistoricalRecognition.DEBATED -> 3
            HistoricalRecognition.NEEDS_REVIEW -> 4
        }
    }

    fun findById(id: String): HistoricalTuningScheme? = schemes.firstOrNull { it.id == id }

    fun defaultScheme(): HistoricalTuningScheme =
        findById(DEFAULT_SCHEME_ID) ?: schemes.first()
}
