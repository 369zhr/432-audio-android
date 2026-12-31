package com.example.audi432

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TraditionalToneEngineTest {
    @Test fun bothSystemsReturnTwelveAscendingLusWithinOneOctave() {
        for (law in listOf("三分损益律", "十二平均律")) {
            val ratios = TraditionalToneEngine.ratios(law)
            assertEquals(12, ratios.size)
            assertEquals(1.0, ratios.first(), 1e-9)
            assertTrue(ratios.all { it >= 1.0 && it < 2.0 })
            assertTrue(ratios.zipWithNext().all { it.first < it.second })
        }
    }

    @Test fun equalTemperamentUsesEqualSemitoneRatio() {
        val ratios = TraditionalToneEngine.ratios("十二平均律")
        val expected = 2.0.pow(1.0 / 12.0)
        ratios.zipWithNext().forEach { (a, b) ->
            assertEquals(expected, b / a, 1e-9)
        }
    }

    @Test fun pentatonicAndGenerationOrdersRemainDistinct() {
        val scale = TraditionalToneEngine.pentatonic("三分损益律", 256.0, 0)
        val generation = TraditionalToneEngine.generationOrder("三分损益律", 256.0, 0)
        assertEquals(listOf("宫", "商", "角", "徵", "羽"), scale.map { it.first })
        assertEquals(listOf("宫", "徵", "商", "羽", "角"), generation.map { it.first })
    }

    @Test fun historicalCatalogHasUniqueIdsAndAnExplicitDefault() {
        val catalog = HistoricalTuningCatalog.schemes
        assertTrue(catalog.size >= 9)
        assertEquals(catalog.size, catalog.map { it.id }.toSet().size)
        assertEquals(
            HistoricalTuningCatalog.DEFAULT_SCHEME_ID,
            HistoricalTuningCatalog.defaultScheme().id
        )
        assertEquals("三分损益十二律", HistoricalTuningCatalog.defaultScheme().name)
    }

    @Test fun archiveOnlyEntriesAreNotAdvertisedAsExecutableAlgorithms() {
        val archiveOnly = HistoricalTuningCatalog.schemes.filter {
            it.implementation == HistoricalImplementation.METADATA_ONLY ||
                it.implementation == HistoricalImplementation.RESEARCH_ONLY ||
                it.implementation == HistoricalImplementation.NEEDS_VERIFICATION
        }
        assertTrue(archiveOnly.isNotEmpty())
        assertTrue(archiveOnly.none { it.implementation == HistoricalImplementation.CALCULATION_CORE })
    }

    @Test fun equalTemperamentAndSanfenAreTheOnlyInitialCalculationCoreEntries() {
        val executableIds = HistoricalTuningCatalog.schemes
            .filter { it.implementation == HistoricalImplementation.CALCULATION_CORE }
            .map { it.id }
            .toSet()
        assertEquals(
            setOf("sanfen_twelve_lu", "zhu_zaiyu_equal_temperament"),
            executableIds
        )
    }

}
