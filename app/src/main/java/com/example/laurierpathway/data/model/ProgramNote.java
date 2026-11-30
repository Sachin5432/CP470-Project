package com.example.laurierpathway.data.model;

/**
 * A line from a program's calendar page that the planner could not turn into a checklist
 * rule (a regulation, a GPA rule, a free-text requirement). Shown verbatim under the
 * checklist so nothing the calendar says is hidden. Read-only, from
 * {@code assets/program_notes.csv}.
 */
public class ProgramNote {

    /** The degree year the note sits under in the calendar, or 0 for the whole program. */
    public final int year;
    public final String text;

    public ProgramNote(int year, String text) {
        this.year = year;
        this.text = text == null ? "" : text.trim();
    }
}
