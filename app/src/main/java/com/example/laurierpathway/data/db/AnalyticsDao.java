package com.example.laurierpathway.data.db;

import androidx.room.Dao;
import androidx.room.Query;

import com.example.laurierpathway.data.model.Program;

import java.util.List;

@Dao
public interface AnalyticsDao {

    @Query("UPDATE programs SET viewCount = viewCount + 1 WHERE programId = :programId")
    void incrementViewCount(String programId);

    @Query("UPDATE programs SET recommendCount = recommendCount + 1 WHERE programId IN (:programIds)")
    void incrementRecommendCounts(List<String> programIds);

    @Query("UPDATE programs SET bookmarkCount = bookmarkCount + 1 WHERE programId = :programId")
    void incrementBookmarkCount(String programId);

    @Query("UPDATE programs SET bookmarkCount = CASE WHEN bookmarkCount > 0 THEN bookmarkCount - 1 ELSE 0 END WHERE programId = :programId")
    void decrementBookmarkCount(String programId);

    @Query("SELECT * FROM programs ORDER BY viewCount DESC, title ASC")
    List<Program> getMostViewedProgramsSync();

    @Query("SELECT * FROM programs ORDER BY recommendCount DESC, title ASC")
    List<Program> getMostRecommendedProgramsSync();

    @Query("SELECT * FROM programs ORDER BY bookmarkCount DESC, title ASC")
    List<Program> getMostBookmarkedProgramsSync();
}
