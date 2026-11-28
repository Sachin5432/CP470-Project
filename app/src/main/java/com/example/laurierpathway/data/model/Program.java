package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "programs")
public class Program {
    @PrimaryKey
    @NonNull
    public String programId;
    public String title;
    public String type;                  // "MINOR" | "OPTION" | "CONCENTRATION"
    public String department;
    public String description;
    public String tags;                  // CSV built from ProgramTag constants
    public double totalCreditsRequired;  // e.g., 3.0 (6 half-credit courses)
    public int viewCount;
    public int recommendCount;
    public int bookmarkCount;

    public Program() {
        this.programId = "";
    }

    @Ignore
    public Program(@NonNull String programId, String title, String type, String department,
                   String description, String tags, double totalCreditsRequired,
                   int viewCount, int recommendCount, int bookmarkCount) {
        this.programId = programId;
        this.title = title;
        this.type = type;
        this.department = department;
        this.description = description;
        this.tags = tags;
        this.totalCreditsRequired = totalCreditsRequired;
        this.viewCount = viewCount;
        this.recommendCount = recommendCount;
        this.bookmarkCount = bookmarkCount;
    }
}
