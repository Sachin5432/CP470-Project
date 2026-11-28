package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "student_bookmarks",
    foreignKeys = @ForeignKey(
        entity = Program.class,
        parentColumns = "programId",
        childColumns = "programId",
        onDelete = ForeignKey.CASCADE
    )
)
public class StudentBookmark {
    @PrimaryKey
    @NonNull
    public String programId;
    public long bookmarkedAt;

    public StudentBookmark() {
        this.programId = "";
    }

    @Ignore
    public StudentBookmark(@NonNull String programId, long bookmarkedAt) {
        this.programId = programId;
        this.bookmarkedAt = bookmarkedAt;
    }
}
