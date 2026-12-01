package com.example.laurierpathway.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.laurierpathway.data.model.QuizAttempt;

import java.util.List;

@Dao
public interface QuizAttemptDao {
    /** Saves one completed quiz and returns its new id. */
    @Insert
    long insert(QuizAttempt attempt);

    /** Every saved attempt, newest first. */
    @Query("SELECT * FROM quiz_attempts ORDER BY takenAt DESC, attemptId DESC")
    List<QuizAttempt> getAllSync();

    @Query("SELECT COUNT(*) FROM quiz_attempts")
    int countSync();

    /** Used by Reset Demo Data. */
    @Query("DELETE FROM quiz_attempts")
    void deleteAll();
}
