package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;

import com.example.laurierpathway.data.model.ProgramTag;
import com.example.laurierpathway.ui.common.NavContract;

import org.junit.Test;

public class FoundationConstantsTest {

    @Test
    public void navContract_definesExpectedIntentExtraKeys() {
        assertEquals("com.example.laurierpathway.EXTRA_PROGRAM_ID", NavContract.EXTRA_PROGRAM_ID);
        assertEquals("com.example.laurierpathway.EXTRA_MATCH_IDS", NavContract.EXTRA_MATCH_IDS);
        assertEquals("com.example.laurierpathway.EXTRA_MATCH_SCORES", NavContract.EXTRA_MATCH_SCORES);
        assertEquals("com.example.laurierpathway.EXTRA_INITIAL_TYPE", NavContract.EXTRA_INITIAL_TYPE);
    }

    @Test
    public void programTag_definesAllSevenCanonicalTags() {
        assertEquals("TECH", ProgramTag.TECH);
        assertEquals("DESIGN", ProgramTag.DESIGN);
        assertEquals("DATA", ProgramTag.DATA);
        assertEquals("BUSINESS", ProgramTag.BUSINESS);
        assertEquals("SCIENCE", ProgramTag.SCIENCE);
        assertEquals("ARTS", ProgramTag.ARTS);
        assertEquals("HEALTH", ProgramTag.HEALTH);
    }
}
