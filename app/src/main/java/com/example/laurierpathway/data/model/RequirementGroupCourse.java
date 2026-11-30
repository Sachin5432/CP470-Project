package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;

/**
 * Join row: an explicit course that can satisfy a requirement group.
 *
 * Only RULE_REQUIRED, RULE_ONE_OF and RULE_CREDITS_FROM_LIST have rows here.
 * RULE_CREDITS_FROM_SUBJECT has none - its pool is derived at runtime from the
 * courses table by subject prefix and level, which keeps the asset small.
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
