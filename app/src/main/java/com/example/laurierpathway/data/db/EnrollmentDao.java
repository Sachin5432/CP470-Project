package com.example.laurierpathway.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.laurierpathway.data.model.FacultyEnrollment;
import com.example.laurierpathway.data.model.MinorPairing;
import com.example.laurierpathway.data.model.ProgramEnrollment;
import com.example.laurierpathway.data.model.SubjectRegistration;

import java.util.List;

/** Reads and writes the four enrollment tables (data from the Registrar's Report). */
@Dao
public interface EnrollmentDao {

    // Saving

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertFaculties(List<FacultyEnrollment> faculties);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertPrograms(List<ProgramEnrollment> programs);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertPairings(List<MinorPairing> pairings);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertSubjects(List<SubjectRegistration> subjects);

    @Query("DELETE FROM faculty_enrollment")
    void clearFaculties();

    @Query("DELETE FROM program_enrollment")
    void clearPrograms();

    @Query("DELETE FROM minor_pairings")
    void clearPairings();

    @Query("DELETE FROM subject_registrations")
    void clearSubjects();

    // Reading

    /** 0 means the enrollment data has not been loaded yet. */
    @Query("SELECT COUNT(*) FROM faculty_enrollment")
    int countFaculties();

    /** Every faculty, biggest first. */
    @Query("SELECT * FROM faculty_enrollment ORDER BY total DESC")
    List<FacultyEnrollment> getFacultiesSync();

    @Query("SELECT * FROM program_enrollment")
    List<ProgramEnrollment> getAllProgramsSync();

    /** The minors students in one major take, most popular first. */
    @Query("SELECT * FROM minor_pairings WHERE majorId = :majorId ORDER BY students DESC")
    List<MinorPairing> getPairingsForMajorSync(String majorId);

    @Query("SELECT * FROM subject_registrations")
    List<SubjectRegistration> getAllSubjectsSync();
}
