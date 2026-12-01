package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;

/**
 * How many students in one major also take one minor or option,
 * for example 74 Honours BSc Computer Science students take the UX Design Minor.
 * From the Registrar's Report (report A7).
 */
@Entity(tableName = "minor_pairings", primaryKeys = {"majorId", "minorId"})
public class MinorPairing {
    @NonNull
    public String majorId = "";

    @NonNull
    public String minorId = "";

    public int students;
}
