package com.example.audi432

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun historicalCatalogDisplayOrderGroupsByRecognitionWithoutClaimingConsensusScores() {
        val ordered = HistoricalTuningCatalog.displayOrder()
        val ranks = ordered.map {
            when (it.recognition) {
                HistoricalRecognition.FOUNDATIONAL -> 0
                HistoricalRecognition.MAJOR -> 1
                HistoricalRecognition.SPECIALIST -> 2
                HistoricalRecognition.DEBATED -> 3
                HistoricalRecognition.NEEDS_REVIEW -> 4
            }
        }
        assertTrue(ranks.zipWithNext().all { (a, b) -> a <= b })
        assertEquals(HistoricalTuningCatalog.schemes.toSet(), ordered.toSet())
        assertEquals(HistoricalTuningCatalog.schemes.size, ordered.size)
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

    @Test fun selectedTwelveLawPitchUsesItsOwnFrequencyNotTheHuangzhongAnchor() {
        val config = ToneConfig(LawMode.SANFEN, 256f, 0)
        val selected = TuningEngine.selectedPitch(config, PitchSelectionKind.TWELVE_LU, 2)
        assertEquals("太簇", selected.name)
        assertEquals(TuningEngine.frequency(config, 2), selected.frequencyHz, 1e-6)
        assertTrue(selected.frequencyHz > config.huangzhongHz)
    }

    @Test fun selectingFiveToneAndTwelveLawProducesDistinctGlobalPitchValues() {
        val config = ToneConfig(LawMode.EQUAL, 432f, 0)
        val fiveTone = TuningEngine.selectedPitch(config, PitchSelectionKind.FIVE_TONE, 3)
        val twelveLaw = TuningEngine.selectedPitch(config, PitchSelectionKind.TWELVE_LU, 3)
        assertEquals("徵", fiveTone.name)
        assertEquals("夹钟", twelveLaw.name)
        assertTrue(kotlin.math.abs(fiveTone.frequencyHz - twelveLaw.frequencyHz) > 0.1)
    }

    @Test fun changingAnchorAndGongPositionChangesEveryDerivedPitchSnapshot() {
        val first = TuningEngine.snapshot(ToneConfig(LawMode.SANFEN, 256f, 0))
        val changed = TuningEngine.snapshot(ToneConfig(LawMode.SANFEN, 300f, 2))
        assertEquals(12, changed.twelveLus.size)
        assertEquals(5, changed.pentatonic.size)
        assertTrue(first.twelveLus[2].frequencyHz != changed.twelveLus[2].frequencyHz)
        assertTrue(first.pentatonic[0].frequencyHz != changed.pentatonic[0].frequencyHz)
    }

    @Test fun activatingHistoricalSchemePreservesUserAnchorAndGongPosition() {
        val current = ToneConfig(LawMode.SANFEN, 432f, 7)
        val equal = ToneSessionRules.configForHistoricalScheme(current, "zhu_zaiyu_equal_temperament")
        assertEquals(ToneConfig(LawMode.EQUAL, 432f, 7), equal)
        val sanfen = ToneSessionRules.configForHistoricalScheme(
            ToneConfig(LawMode.EQUAL, 300f, 4), HistoricalTuningCatalog.DEFAULT_SCHEME_ID
        )
        assertEquals(ToneConfig(LawMode.SANFEN, 300f, 4), sanfen)
    }

    @Test fun activatingHistoricalSchemePreservesSelectedPitchKindAndBothIndices() {
        val fiveTone = ToneSessionSnapshot(
            ToneConfig(LawMode.SANFEN, 432f, 7), 4, 9,
            PitchSelectionKind.FIVE_TONE, HistoricalTuningCatalog.DEFAULT_SCHEME_ID
        )
        val equalFiveTone = ToneSessionRules.stateForHistoricalScheme(fiveTone, "zhu_zaiyu_equal_temperament")
        assertEquals(4, equalFiveTone?.selectedToneIndex)
        assertEquals(9, equalFiveTone?.selectedLyuIndex)
        assertEquals(PitchSelectionKind.FIVE_TONE, equalFiveTone?.pitchSelectionKind)
        assertEquals(LawMode.EQUAL, equalFiveTone?.config?.law)
        assertEquals(432f, equalFiveTone?.config?.huangzhongHz)
        assertEquals(7, equalFiveTone?.config?.gongIndex)

        val twelveLu = fiveTone.copy(selectedToneIndex = 2, selectedLyuIndex = 10,
            pitchSelectionKind = PitchSelectionKind.TWELVE_LU)
        val sanfenTwelveLu = ToneSessionRules.stateForHistoricalScheme(
            twelveLu, HistoricalTuningCatalog.DEFAULT_SCHEME_ID)
        assertEquals(2, sanfenTwelveLu?.selectedToneIndex)
        assertEquals(10, sanfenTwelveLu?.selectedLyuIndex)
        assertEquals(PitchSelectionKind.TWELVE_LU, sanfenTwelveLu?.pitchSelectionKind)
        assertEquals(LawMode.SANFEN, sanfenTwelveLu?.config?.law)
    }

    @Test fun nonExecutableHistoricalSchemeCannotChangeTheCalculationConfiguration() {
        val current = ToneConfig(LawMode.EQUAL, 432f, 7)
        assertNull(ToneSessionRules.configForHistoricalScheme(current, "jing_fang_sixty_lu"))
        assertNull(ToneSessionRules.configForHistoricalScheme(current, "unknown_scheme"))
    }

    @Test fun executableHistoricalSchemesAreMappedToTheirMatchingCalculationSystems() {
        val sanfen = HistoricalTuningCatalog.findById(HistoricalTuningCatalog.DEFAULT_SCHEME_ID)
        val equal = HistoricalTuningCatalog.findById("zhu_zaiyu_equal_temperament")
        assertEquals(HistoricalImplementation.CALCULATION_CORE, sanfen?.implementation)
        assertEquals(HistoricalImplementation.CALCULATION_CORE, equal?.implementation)
        assertEquals(LawMode.SANFEN, LawMode.valueOf("SANFEN"))
        assertEquals(LawMode.EQUAL, LawMode.valueOf("EQUAL"))
    }

    @Test fun rotatedPentatonicUsesTheSelectedTwelveLuPitchClasses() {
        val steps = listOf(0, 2, 4, 7, 9)
        for (law in listOf(LawMode.SANFEN, LawMode.EQUAL)) {
            val lawRatios = TuningEngine.ratios(law)
            for (gong in 0..11) {
                val config = ToneConfig(law, 256f, gong)
                val actual = TuningEngine.pentatonic(config)
                assertEquals(5, actual.size)
                steps.forEachIndexed { degree, offset ->
                    val absoluteStep = gong + offset
                    val expected = 256.0 * lawRatios[absoluteStep % 12] *
                        2.0.pow((absoluteStep / 12).toDouble())
                    assertEquals(
                        "law=$law gong=$gong degree=$degree",
                        expected,
                        actual[degree].frequencyHz,
                        1e-4
                    )
                }
            }
        }
    }

    @Test fun generationOrderReusesTheRotatedPentatonicPitchValues() {
        val expectedNames = listOf("宫", "徵", "商", "羽", "角")
        for (law in listOf(LawMode.SANFEN, LawMode.EQUAL)) {
            for (gong in 0..11) {
                val config = ToneConfig(law, 256f, gong)
                val scale = TuningEngine.pentatonic(config)
                val generation = TuningEngine.generationOrder(config)
                assertEquals(expectedNames, generation.map { it.name })
                val expectedFrequencies = listOf(
                    scale[0].frequencyHz, scale[3].frequencyHz, scale[1].frequencyHz,
                    scale[4].frequencyHz, scale[2].frequencyHz
                )
                generation.zip(expectedFrequencies).forEach { (actual, expected) ->
                    assertEquals(expected, actual.frequencyHz, 1e-9)
                }
            }
        }
    }


    @Test fun sanfenBaseGongMatchesTraditionalFiveToneRatios() {
        val scale = TuningEngine.pentatonic(ToneConfig(LawMode.SANFEN, 256f, 0))
        val expected = listOf(256.0, 288.0, 324.0, 384.0, 432.0)
        scale.zip(expected).forEach { (pitch, hz) ->
            assertEquals(hz, pitch.frequencyHz, 1e-6)
        }
    }

    @Test fun equalTemperamentBaseGongUsesTheExpectedPentatonicSemitoneSteps() {
        val scale = TuningEngine.pentatonic(ToneConfig(LawMode.EQUAL, 256f, 0))
        val steps = listOf(0, 2, 4, 7, 9)
        scale.zip(steps).forEach { (pitch, step) ->
            assertEquals(256.0 * 2.0.pow(step / 12.0), pitch.frequencyHz, 1e-6)
        }
    }


    @Test fun selectedPitchAlwaysMatchesTheCorrespondingVisibleToneOrLuForEveryRotation() {
        for (law in listOf(LawMode.SANFEN, LawMode.EQUAL)) {
            for (gong in 0..11) {
                val config = ToneConfig(law, 256f, gong)
                val snapshot = TuningEngine.snapshot(config)

                snapshot.pentatonic.indices.forEach { index ->
                    val selected = TuningEngine.selectedPitch(config, PitchSelectionKind.FIVE_TONE, index)
                    assertEquals("five-tone law=$law gong=$gong index=$index",
                        snapshot.pentatonic[index].frequencyHz, selected.frequencyHz, 1e-9)
                    assertEquals(snapshot.pentatonic[index].name, selected.name)
                }

                snapshot.twelveLus.indices.forEach { index ->
                    val selected = TuningEngine.selectedPitch(config, PitchSelectionKind.TWELVE_LU, index)
                    assertEquals("twelve-lu law=$law gong=$gong index=$index",
                        snapshot.twelveLus[index].frequencyHz, selected.frequencyHz, 1e-9)
                    assertEquals(snapshot.twelveLus[index].name, selected.name)
                }
            }
        }
    }

    @Test fun traditionalMusicLabFacadeMatchesTheGlobalEngineForEveryLawAndGong() {
        for (law in listOf(LawMode.SANFEN, LawMode.EQUAL)) {
            for (gong in 0..11) {
                val config = ToneConfig(law, 432f, gong)
                val label = law.title
                val facadeLus = TraditionalToneEngine.l吕Names
                assertEquals(TuningEngine.luNames, facadeLus)
                TuningEngine.snapshot(config).twelveLus.forEachIndexed { index, pitch ->
                    assertEquals(
                        "law=$law gong=$gong lu=$index",
                        pitch.frequencyHz,
                        TraditionalToneEngine.frequency(label, 432.0, index),
                        1e-9
                    )
                }
                val facadeTones = TraditionalToneEngine.pentatonic(label, 432.0, gong)
                TuningEngine.pentatonic(config).zip(facadeTones).forEach { (engine, facade) ->
                    assertEquals(engine.name, facade.first)
                    assertEquals(engine.frequencyHz, facade.second, 1e-9)
                }
            }
        }
    }

    @Test fun selectedPitchRespondsToEveryGlobalParameter() {
        val baseline = ToneConfig(LawMode.SANFEN, 256f, 0)
        val changedLaw = baseline.copy(law = LawMode.EQUAL)
        val changedAnchor = baseline.copy(huangzhongHz = 300f)
        val changedGong = baseline.copy(gongIndex = 4)

        val baselinePitch = TuningEngine.selectedPitch(baseline, PitchSelectionKind.FIVE_TONE, 2)
        assertTrue(baselinePitch.frequencyHz != TuningEngine.selectedPitch(
            changedLaw, PitchSelectionKind.FIVE_TONE, 2).frequencyHz)
        assertTrue(baselinePitch.frequencyHz != TuningEngine.selectedPitch(
            changedAnchor, PitchSelectionKind.FIVE_TONE, 2).frequencyHz)
        assertTrue(baselinePitch.frequencyHz != TuningEngine.selectedPitch(
            changedGong, PitchSelectionKind.FIVE_TONE, 2).frequencyHz)
    }


    @Test fun customToneProfilesAreNormalizedWithoutChangingTheirSelectedLaw() {
        val profile = ToneProfileRules.normalize(
            ToneProfile("  我的宫调  ", ToneConfig(LawMode.EQUAL, 999f, 18))
        )
        assertEquals("我的宫调", profile?.name)
        assertEquals(LawMode.EQUAL, profile?.config?.law)
        assertEquals(440f, profile?.config?.huangzhongHz)
        assertEquals(11, profile?.config?.gongIndex)
    }

    @Test fun renamingCustomToneProfilePreservesItsSavedTuningConfiguration() {
        val original = ToneProfile("旧名称", ToneConfig(LawMode.EQUAL, 432f, 7))
        val renamed = ToneProfileRules.rename(original, " 新名称 ")
        assertEquals("新名称", renamed?.name)
        assertEquals(original.config, renamed?.config)
    }

    @Test fun invalidCustomToneProfileValuesFallBackSafelyAndBlankNamesAreRejected() {
        val profile = ToneProfileRules.normalize(
            ToneProfile("  安全默认  ", ToneConfig(LawMode.SANFEN, Float.NaN, -4))
        )
        assertEquals(256f, profile?.config?.huangzhongHz)
        assertEquals(0, profile?.config?.gongIndex)
        assertEquals(null, ToneProfileRules.normalize(
            ToneProfile("   ", ToneConfig(LawMode.SANFEN, 256f, 0))
        ))
    }

    @Test fun sanfenTwelveLuRatiosMatchTheNamedHistoricalCycle() {
        val expected = listOf(
            1.0,
            2187.0 / 2048.0,
            9.0 / 8.0,
            19683.0 / 16384.0,
            81.0 / 64.0,
            177147.0 / 131072.0,
            729.0 / 512.0,
            3.0 / 2.0,
            6561.0 / 4096.0,
            27.0 / 16.0,
            59049.0 / 32768.0,
            243.0 / 128.0
        )
        val actual = TuningEngine.ratios(LawMode.SANFEN)
        assertEquals(12, actual.size)
        actual.zip(expected).forEachIndexed { index, pair ->
            assertEquals("lü=" + TuningEngine.luNames[index], pair.second, pair.first, 1e-12)
        }
    }


    @Test fun selectedPitchMaps440HzReferenceToTheSelectedToneTarget() {
        val config = ToneConfig(LawMode.SANFEN, 256f, 0)
        val expected = listOf(256.0, 288.0, 324.0, 384.0, 432.0)
        expected.forEachIndexed { index, target ->
            val state = ToneSessionSnapshot(config, index, 0, PitchSelectionKind.FIVE_TONE,
                HistoricalTuningCatalog.DEFAULT_SCHEME_ID)
            assertEquals(target, 440.0 * TuningEngine.selectedPitchToA4Ratio(state), 1e-6)
        }
        for (index in 0..11) {
            val state = ToneSessionSnapshot(config, 0, index, PitchSelectionKind.TWELVE_LU,
                HistoricalTuningCatalog.DEFAULT_SCHEME_ID)
            assertEquals(TuningEngine.frequency(config, index),
                440.0 * TuningEngine.selectedPitchToA4Ratio(state), 1e-6)
        }
    }

    @Test fun selectedPitchMappingChangesWithLawAnchorAndGongSelection() {
        val base = ToneConfig(LawMode.SANFEN, 256f, 0)
        val state = ToneSessionSnapshot(base, 2, 0, PitchSelectionKind.FIVE_TONE,
            HistoricalTuningCatalog.DEFAULT_SCHEME_ID)
        val baseline = 440.0 * TuningEngine.selectedPitchToA4Ratio(state)
        assertEquals(324.0, baseline, 1e-6)
        assertTrue(baseline != 440.0 * TuningEngine.selectedPitchToA4Ratio(
            state.copy(config = base.copy(law = LawMode.EQUAL))))
        assertTrue(baseline != 440.0 * TuningEngine.selectedPitchToA4Ratio(
            state.copy(config = base.copy(huangzhongHz = 300f))))
        assertTrue(baseline != 440.0 * TuningEngine.selectedPitchToA4Ratio(
            state.copy(config = base.copy(gongIndex = 2))))
    }

    @Test fun immutableSessionSnapshotProducesSameAudioMappingAsVisibleSelection() {
        val state = ToneSessionSnapshot(
            ToneConfig(LawMode.SANFEN, 256f, 4), 3, 8,
            PitchSelectionKind.FIVE_TONE, HistoricalTuningCatalog.DEFAULT_SCHEME_ID
        )
        val expectedRatio = TuningEngine.selectedPitch(state).frequencyHz / 440.0
        assertEquals(
            expectedRatio,
            TuningEngine.selectedPitchToA4Ratio(state),
            1e-12
        )
    }

    @Test fun pitchDeviationUsesCurrentTargetAndSignedCents() {
        val target = TuningEngine.selectedPitch(ToneConfig(LawMode.SANFEN, 256f, 0), PitchSelectionKind.FIVE_TONE, 0)
        assertEquals(256.0, target.frequencyHz, 0.0001)
        assertEquals(0.0, TuningEngine.deviationCents(256.0, target.frequencyHz)!!, 0.0001)
        assertEquals(100.0, TuningEngine.deviationCents(target.frequencyHz * 2.0.pow(100.0 / 1200.0), target.frequencyHz)!!, 0.0001)
        assertEquals(-100.0, TuningEngine.deviationCents(target.frequencyHz / 2.0.pow(100.0 / 1200.0), target.frequencyHz)!!, 0.0001)
    }

    @Test fun pitchDeviationRejectsInvalidFrequencies() {
        assertNull(TuningEngine.deviationCents(0.0, 440.0))
        assertNull(TuningEngine.deviationCents(Double.NaN, 440.0))
        assertNull(TuningEngine.deviationCents(440.0, Double.POSITIVE_INFINITY))
    }

    @Test fun immutableSessionSnapshotResolvesTheSameGlobalPitchForBothSelectionModes() {
        val config = ToneConfig(LawMode.SANFEN, 288f, 4)
        val fiveToneState = ToneSessionSnapshot(
            config, selectedToneIndex = 3, selectedLyuIndex = 8,
            pitchSelectionKind = PitchSelectionKind.FIVE_TONE,
            activeHistoricalSchemeId = HistoricalTuningCatalog.DEFAULT_SCHEME_ID
        )
        val twelveLuState = fiveToneState.copy(pitchSelectionKind = PitchSelectionKind.TWELVE_LU)
        assertEquals(
            TuningEngine.selectedPitch(config, PitchSelectionKind.FIVE_TONE, 3),
            TuningEngine.selectedPitch(fiveToneState)
        )
        assertEquals(
            TuningEngine.selectedPitch(config, PitchSelectionKind.TWELVE_LU, 8),
            TuningEngine.selectedPitch(twelveLuState)
        )
    }
}
