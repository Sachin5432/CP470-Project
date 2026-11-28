package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "career_outcomes",
    indices = {@Index("programId")},
    foreignKeys = @ForeignKey(
        entity = Program.class,
        parentColumns = "programId",
        childColumns = "programId",
        onDelete = ForeignKey.CASCADE
    )
)
public class CareerOutcome {
    @PrimaryKey(autoGenerate = true)
    public int outcomeId;
    @NonNull
    public String programId;
    public String jobTitle;
    public String industry;

    public CareerOutcome() {
        this.programId = "";
    }

    @Ignore
    public CareerOutcome(@NonNull String programId, String jobTitle, String industry) {
        this.programId = programId;
        this.jobTitle = jobTitle;
        this.industry = industry;
    }
}
