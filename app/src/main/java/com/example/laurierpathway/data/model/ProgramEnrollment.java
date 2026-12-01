package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * How many students are in one of the app's programs (a major, minor or option).
 * From the Registrar's Report (report A7).
 */
@Entity(tableName = "program_enrollment")
public class ProgramEnrollment {
    @PrimaryKey
    @NonNull
    public String programId = "";

    /** Students who have this program as a major, minor or option. */
    public int students;

    /** Of those, how many are new first year students this term. */
    public int newStudents;
}
