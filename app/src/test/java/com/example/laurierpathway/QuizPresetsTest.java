package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.controller.QuizPresets;
import com.example.laurierpathway.controller.QuizPresets.Preset;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Tests for the Demo fill presets on the quiz screen. */
public class QuizPresetsTest {

    @Test
    public void thereIsOnePresetPerInterestPlusRandom() {
        assertEquals(QuizQuestionBank.TAG_COUNT + 1, QuizPresets.all().size());
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            assertNotNull("no preset for " + tag, QuizPresets.byKey(tag));
        }
        assertTrue(QuizPresets.byKey(QuizPresets.RANDOM).isRandom());
        assertNull(QuizPresets.byKey("NOPE"));
        assertEquals(QuizPresets.all().size(), QuizPresets.labels().length);
    }

    @Test
    public void everyPresetFillsEveryItemWithALegalAnswer() {
        for (Preset preset : QuizPresets.all()) {
            int[] r = QuizPresets.responsesFor(preset, new Random(7));
            assertEquals(QuizQuestionBank.TOTAL_ITEMS, r.length);
            for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
                assertTrue(preset.key + " item " + item.id, item.accepts(r[item.id]));
            }
            QuizScorer.toInterest(r);   // throws if anything is invalid
        }
    }

    @Test
    public void eachInterestPresetScoresItsTagFirstAndItsRelatedTagSecond() {
        for (Preset preset : QuizPresets.all()) {
            if (preset.isRandom()) continue;
            int[] r = QuizPresets.responsesFor(preset, null);
            Map<String, Integer> interest = QuizScorer.toInterest(r);
            assertEquals(preset.key, 100, (int) interest.get(preset.key));
            assertEquals(preset.key, 75, (int) interest.get(preset.relatedTag));
            List<String> strongest = QuizScorer.strongestTags(r, 2);
            assertEquals(Arrays.asList(preset.key, preset.relatedTag), strongest);
        }
    }

    @Test
    public void techPresetPutsTheTechAndDataProgramsOnTop() {
        List<Program> programs = Arrays.asList(
                new Program("MINOR_COMPUTER_SCIENCE", "CS", "MINOR", "D", "", "TECH,DATA", 3.0, 0, 0, 0),
                new Program("MINOR_UX", "UX", "MINOR", "D", "", "DESIGN,TECH", 3.0, 0, 0, 0),
                new Program("MINOR_ENGLISH", "English", "MINOR", "D", "", "ARTS", 3.0, 0, 0, 0));
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(
                QuizPresets.responsesFor(QuizPresets.byKey("TECH"), null), programs);
        assertEquals("MINOR_COMPUTER_SCIENCE", ranked.get(0).programId);
        assertEquals("MINOR_ENGLISH", ranked.get(2).programId);
    }

    @Test
    public void interestPresetsAreDeterministicAndRandomFollowsItsSeed() {
        Preset tech = QuizPresets.byKey("TECH");
        assertEquals(Arrays.toString(QuizPresets.responsesFor(tech, new Random(1))),
                Arrays.toString(QuizPresets.responsesFor(tech, new Random(2))));
        Preset random = QuizPresets.byKey(QuizPresets.RANDOM);
        assertEquals(Arrays.toString(QuizPresets.responsesFor(random, new Random(42))),
                Arrays.toString(QuizPresets.responsesFor(random, new Random(42))));
    }

    @Test(expected = IllegalArgumentException.class)
    public void nullPresetIsRejected() {
        QuizPresets.responsesFor(null, null);
    }
}
