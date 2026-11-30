package com.example.laurierpathway.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.StudentBookmark;

import java.util.List;

@Dao
public interface ProgramDao {

    @Query("SELECT COUNT(*) FROM programs")
    int getProgramCount();

    @Query("SELECT * FROM programs ORDER BY title ASC")
    List<Program> getAllProgramsSync();

    @Query("SELECT * FROM programs WHERE type = :type ORDER BY title ASC")
    List<Program> getProgramsByTypeSync(String type);

    @Query("SELECT * FROM programs WHERE programId = :programId LIMIT 1")
    Program getProgramByIdSync(String programId);

    /**
     * Updates one program's credit total in place. Used by the requirements top-up on an
     * upgraded install; an UPDATE (not a REPLACE insert) so the cascade from programs does
     * not delete the student's bookmarks and the program's cross-refs.
     */
    @Query("UPDATE programs SET totalCreditsRequired = :total WHERE programId = :programId")
    void updateTotalCredits(String programId, double total);

    @Query("SELECT c.* FROM courses c " +
           "INNER JOIN program_course_cross_ref ref ON c.courseCode = ref.courseCode " +
           "WHERE ref.programId = :programId ORDER BY c.courseCode ASC")
    List<Course> getCoursesForProgramSync(String programId);

    @Query("SELECT * FROM career_outcomes WHERE programId = :programId ORDER BY outcomeId ASC")
    List<CareerOutcome> getCareerOutcomesForProgramSync(String programId);

    @Query("SELECT p.* FROM programs p " +
           "INNER JOIN student_bookmarks b ON p.programId = b.programId " +
           "ORDER BY b.bookmarkedAt DESC")
    List<Program> getBookmarkedProgramsSync();

    @Query("SELECT EXISTS(SELECT 1 FROM student_bookmarks WHERE programId = :programId)")
    boolean isBookmarkedSync(String programId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertBookmark(StudentBookmark bookmark);

    @Query("DELETE FROM student_bookmarks WHERE programId = :programId")
    void deleteBookmarkById(String programId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertPrograms(List<Program> programs);

    /** Adds programs not already present. IGNORE, so existing rows (and their cascades) are kept. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertProgramsIfAbsent(List<Program> programs);

    /** Adds program-course links not already present. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertCrossRefsIfAbsent(List<ProgramCourseCrossRef> crossRefs);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertCrossRefs(List<ProgramCourseCrossRef> crossRefs);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertCareerOutcomes(List<CareerOutcome> outcomes);

    @Query("DELETE FROM student_bookmarks")
    void clearAllBookmarks();

    @Query("DELETE FROM career_outcomes")
    void clearAllCareerOutcomes();

    @Query("DELETE FROM program_course_cross_ref")
    void clearAllCrossRefs();

    @Query("DELETE FROM programs")
    void clearAllPrograms();
}
