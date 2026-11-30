package com.example.laurierpathway.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.model.RequirementGroupCourse;

import java.util.List;

/** Degree Path Planner requirement rules (requirement_groups + requirement_group_courses). */
@Dao
public interface RequirementDao {

    @Query("SELECT * FROM requirement_groups WHERE programId = :programId ORDER BY sortOrder")
    List<RequirementGroup> getGroupsForProgram(String programId);

    @Query("SELECT * FROM requirement_group_courses WHERE groupId IN (:groupIds)")
    List<RequirementGroupCourse> getCoursesForGroups(List<String> groupIds);

    @Query("SELECT * FROM requirement_groups ORDER BY programId, sortOrder")
    List<RequirementGroup> getAllGroups();

    @Query("SELECT * FROM requirement_group_courses")
    List<RequirementGroupCourse> getAllGroupCourses();

    @Query("SELECT COUNT(*) FROM requirement_groups WHERE programId = :programId")
    int countGroups(String programId);

    /** Total rows; 0 means the planner data has never been loaded on this install. */
    @Query("SELECT COUNT(*) FROM requirement_groups")
    int countAllGroups();

    @Query("SELECT COUNT(*) FROM requirement_group_courses")
    int countAllGroupCourses();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertGroups(List<RequirementGroup> groups);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertGroupCourses(List<RequirementGroupCourse> rows);

    @Query("DELETE FROM requirement_groups")
    void clearGroups();

    @Query("DELETE FROM requirement_group_courses")
    void clearGroupCourses();
}
