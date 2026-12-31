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
}
