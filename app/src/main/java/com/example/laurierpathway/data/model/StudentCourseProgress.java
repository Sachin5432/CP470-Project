package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "student_course_progress",
    foreignKeys = @ForeignKey(
        entity = Course.class,
        parentColumns = "courseCode",
        childColumns = "courseCode",
        onDelete = ForeignKey.CASCADE
    )
)
public class StudentCourseProgress {
    @PrimaryKey
    @NonNull
    public String courseCode;
    public boolean isCompleted;
    public long updatedAt;

    public StudentCourseProgress() {
        this.courseCode = "";
    }

    @Ignore
    public StudentCourseProgress(@NonNull String courseCode, boolean isCompleted, long updatedAt) {
        this.courseCode = courseCode;
        this.isCompleted = isCompleted;
        this.updatedAt = updatedAt;
    }
}
