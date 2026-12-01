package com.example.laurierpathway.ui.common;

/** The names of the extras that screens pass to each other in an Intent. */
public final class NavContract {

    private NavContract() {
        // Only constants, so no objects are needed.
    }

    public static final String EXTRA_PROGRAM_ID   = "com.example.laurierpathway.EXTRA_PROGRAM_ID";
    public static final String EXTRA_MATCH_IDS    = "com.example.laurierpathway.EXTRA_MATCH_IDS";
    public static final String EXTRA_MATCH_SCORES = "com.example.laurierpathway.EXTRA_MATCH_SCORES";
    public static final String EXTRA_QUIZ_RESPONSES = "com.example.laurierpathway.EXTRA_QUIZ_RESPONSES";
    public static final String EXTRA_INITIAL_TYPE = "com.example.laurierpathway.EXTRA_INITIAL_TYPE";
    /** The major a current student picked in the quiz (missing for a future student). */
    public static final String EXTRA_ENROLLED_MAJOR = "com.example.laurierpathway.EXTRA_ENROLLED_MAJOR";
}
