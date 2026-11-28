package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "courses")
public class Course {
    @PrimaryKey
    @NonNull
    public String courseCode;
    public String title;
    public double credits;

    public Course() {
        this.courseCode = "";
    }

    @Ignore
    public Course(@NonNull String courseCode, String title, double credits) {
        this.courseCode = courseCode;
        this.title = title;
        this.credits = credits;
    }
}
