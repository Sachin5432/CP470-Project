package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * How many course registrations a subject has this term, for example CP has 5,048.
 * From the Registrar's Report (report C2).
 */
@Entity(tableName = "subject_registrations")
public class SubjectRegistration {
    @PrimaryKey
    @NonNull
    public String subject = "";        // the letters of a course code, for example "CP"

    public int registrations;
}
