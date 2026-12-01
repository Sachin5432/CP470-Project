package com.example.laurierpathway.data.model;

/** A program paired with how well it matched the student's quiz answers (0 to 100). */
public class ProgramMatch {
    public final String programId;
    public final int matchPercent;

    public ProgramMatch(String programId, int matchPercent) {
        this.programId = programId;
        this.matchPercent = matchPercent;
    }

    @Override
    public String toString() {
        return programId + "=" + matchPercent + "%";
    }
}
