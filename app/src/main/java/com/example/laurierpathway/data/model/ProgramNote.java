package com.example.laurierpathway.data.model;

/**
 * A line from a program's calendar page that is not a checklist rule, for example
 * a GPA rule. It is shown under the checklist as it is written in the calendar.
 * Comes from assets/program_notes.csv.
 */
public class ProgramNote {

    /** The year this note belongs to, or 0 for the whole program. */
    public final int year;
    public final String text;

    public ProgramNote(int year, String text) {
        this.year = year;
        if (text == null) {
            this.text = "";
        } else {
            this.text = text.trim();
        }
    }
}
