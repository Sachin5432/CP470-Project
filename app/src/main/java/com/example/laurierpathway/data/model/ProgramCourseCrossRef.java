package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;

@Entity(
    tableName = "program_course_cross_ref",
    primaryKeys = {"programId", "courseCode"},
    indices = {@Index("programId"), @Index("courseCode")},
    foreignKeys = {
        @ForeignKey(
            entity = Program.class,
            parentColumns = "programId",
            childColumns = "programId",
            onDelete = ForeignKey.CASCADE
        ),
        @ForeignKey(
            entity = Course.class,
            parentColumns = "courseCode",
            childColumns = "courseCode",
            onDelete = ForeignKey.CASCADE
        )
    }
)
public class ProgramCourseCrossRef {
    @NonNull
    public String programId;
    @NonNull
    public String courseCode;
    public boolean isRequired;

    public ProgramCourseCrossRef() {
        this.programId = "";
        this.courseCode = "";
    }

    @Ignore
    public ProgramCourseCrossRef(@NonNull String programId, @NonNull String courseCode, boolean isRequired) {
        this.programId = programId;
        this.courseCode = courseCode;
        this.isRequired = isRequired;
    }
}
