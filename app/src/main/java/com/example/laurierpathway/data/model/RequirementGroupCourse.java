package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;

/**
 * Links a requirement group to one course that counts toward it.
 *
 * Only REQUIRED, ONE_OF and CREDITS_FROM_LIST groups have rows here.
 * A CREDITS_FROM_SUBJECT group has none, because its courses are found
 * from the subject code and level instead.
 */
@Entity(
    tableName = "requirement_group_courses",
    primaryKeys = {"groupId", "courseCode"},
    indices = {@Index("groupId"), @Index("courseCode")},
    foreignKeys = @ForeignKey(
        entity = RequirementGroup.class,
        parentColumns = "groupId",
        childColumns = "groupId",
        onDelete = ForeignKey.CASCADE
    )
)
public class RequirementGroupCourse {

    @NonNull
    public String groupId;

    @NonNull
    public String courseCode;

    public RequirementGroupCourse() {
        this.groupId = "";
        this.courseCode = "";
    }

    @Ignore
    public RequirementGroupCourse(@NonNull String groupId, @NonNull String courseCode) {
        this.groupId = groupId;
        this.courseCode = courseCode;
    }
}
