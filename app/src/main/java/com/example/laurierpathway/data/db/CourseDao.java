package com.example.laurierpathway.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.StudentCourseProgress;

import java.util.List;

@Dao
public interface CourseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertCourses(List<Course> courses);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertCourseProgress(StudentCourseProgress progress);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertCourseProgressList(List<StudentCourseProgress> progressList);

    @Query("SELECT courseCode FROM student_course_progress WHERE isCompleted = 1")
    List<String> getCompletedCourseCodesSync();

    @Query("DELETE FROM student_course_progress")
    void clearAllCourseProgress();

    @Query("DELETE FROM courses")
    void clearAllCourses();
}
