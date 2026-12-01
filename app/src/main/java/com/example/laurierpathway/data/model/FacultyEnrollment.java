package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** How many students are in one faculty. From the Registrar's Report (report A1). */
@Entity(tableName = "faculty_enrollment")
public class FacultyEnrollment {
    @PrimaryKey
    @NonNull
    public String faculty = "";        // for example "Science"

    public int undergradFullTime;
    public int undergradPartTime;
    public int undergradTotal;
    public int graduateTotal;
    public int total;                  // undergraduate and graduate together
}
