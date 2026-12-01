package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.ProgramTag;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Ready made quiz answers for the "Demo fill" button, so the quiz can be shown
 * in a demo or tested without answering all 35 questions by hand.
 *
 * An interest preset answers like a student who likes one area most:
 *   questions for the main tag      are answered 4
 *   questions for the related tag   are answered 3
 *   every other question            is answered 1 or 2
 *
 * So the main tag always scores 100% and the related tag 75%.
 */
public final class QuizPresets {

    /** The key of the preset that picks random answers. */
    public static final String RANDOM = "RANDOM";

    /** One choice in the Demo fill list. */
    public static final class Preset {
        public final String key;          // the main tag, or RANDOM
        public final String label;        // the text shown in the list
        public final String relatedTag;   // the second favourite tag (null for RANDOM)

        Preset(String key, String label, String relatedTag) {
            this.key = key;
            this.label = label;
            this.relatedTag = relatedTag;
        }

        public boolean isRandom() {
            return key.equals(RANDOM);
        }
    }

    private static final List<Preset> PRESETS = new ArrayList<>();

    static {
        PRESETS.add(new Preset(ProgramTag.TECH,     "Tech and coding",     ProgramTag.DATA));
        PRESETS.add(new Preset(ProgramTag.DESIGN,   "Design and UX",       ProgramTag.TECH));
        PRESETS.add(new Preset(ProgramTag.DATA,     "Data and math",       ProgramTag.TECH));
        PRESETS.add(new Preset(ProgramTag.BUSINESS, "Business",            ProgramTag.DATA));
        PRESETS.add(new Preset(ProgramTag.SCIENCE,  "Science",             ProgramTag.HEALTH));
        PRESETS.add(new Preset(ProgramTag.ARTS,     "Arts and humanities", ProgramTag.DESIGN));
        PRESETS.add(new Preset(ProgramTag.HEALTH,   "Health",              ProgramTag.SCIENCE));
        PRESETS.add(new Preset(RANDOM,              "Random answers",      null));
    }

    private QuizPresets() {
        // Only static methods, so no objects are needed.
    }

    /** All presets in the order they appear in the list. */
    public static List<Preset> all() {
        return new ArrayList<>(PRESETS);
    }

    /** The labels to show in the list, in the same order as all(). */
    public static String[] labels() {
        String[] labels = new String[PRESETS.size()];
        for (int i = 0; i < PRESETS.size(); i++) {
            labels[i] = PRESETS.get(i).label;
        }
        return labels;
    }

    /** Finds a preset by its key, or returns null. */
    public static Preset byKey(String key) {
        for (Preset preset : PRESETS) {
            if (preset.key.equals(key)) {
                return preset;
            }
        }
        return null;
    }

    /**
     * Makes a full set of 35 answers for a preset.
     *
     * @param random used only by the RANDOM preset (null makes a new one)
     */
    public static int[] responsesFor(Preset preset, Random random) {
        if (preset == null) {
            throw new IllegalArgumentException("preset must not be null");
        }
        if (random == null) {
            random = new Random();
        }

        int[] answers = new int[QuizQuestionBank.TOTAL_ITEMS];

        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            int answer;
            if (preset.isRandom()) {
                answer = random.nextInt(5);               // 0 to 4
            } else if (item.tag.equals(preset.key)) {
                answer = 4;                               // the main interest
            } else if (item.tag.equals(preset.relatedTag)) {
                answer = 3;                               // the related interest
            } else if (item.id % 2 == 0) {
                answer = 1;                               // everything else is low
            } else {
                answer = 2;
            }
            answers[item.id] = answer;
        }
        return answers;
    }
}
