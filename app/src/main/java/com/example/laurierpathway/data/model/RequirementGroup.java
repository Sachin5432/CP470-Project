package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * One requirement inside a program, for example "CP104 is required"
 * or "1.5 credits of CP courses at 300 level or above".
 *
 * A program's checklist is a list of these groups.
 * ruleType says what kind of rule it is (see the RULE_ constants below).
 */
@Entity(
    tableName = "requirement_groups",
    indices = {@Index("programId")},
    foreignKeys = @ForeignKey(
        entity = Program.class,
        parentColumns = "programId",
        childColumns = "programId",
        onDelete = ForeignKey.CASCADE
    )
)
public class RequirementGroup {

    /** One named course must be completed. */
    public static final String RULE_REQUIRED = "REQUIRED";
    /** Any one course from a list. */
    public static final String RULE_ONE_OF = "ONE_OF";
    /** A number of credits from a list of courses. */
    public static final String RULE_CREDITS_FROM_LIST = "CREDITS_FROM_LIST";
    /** A number of credits from one subject, within a level range. */
    public static final String RULE_CREDITS_FROM_SUBJECT = "CREDITS_FROM_SUBJECT";
    /**
     * A number of credits from any course (free electives in a major).
     * The subject field holds the major's own subjects, used only for suggestions.
     */
    public static final String RULE_ELECTIVE = "ELECTIVE";

    /** The program type used for honours majors. */
    public static final String TYPE_MAJOR = "MAJOR";

    @PrimaryKey
    @NonNull
    public String groupId;

    @NonNull
    public String programId;

    /** Where this group appears in the checklist. */
    public int sortOrder;

    @NonNull
    public String ruleType;

    /** The credits this group needs. Always more than 0. */
    public double creditsNeeded;

    /** For subject rules, the subject codes separated by "|", for example "CP" or "MA|ST". */
    public String subject;

    /** The lowest course number allowed, for example 200. 0 means no limit. */
    public int minLevel;

    /** The highest course number allowed, for example 199 for 100 level only. 0 means no limit. */
    public int maxLevel;

    /** The title shown on the checklist row. */
    public String label;

    /** The year (1 to 4) this requirement belongs to, or 0 for any year. Minors are always 0. */
    @ColumnInfo(defaultValue = "0")
    public int year;

    public RequirementGroup() {
        this.groupId = "";
        this.programId = "";
        this.ruleType = RULE_REQUIRED;
        this.subject = "";
        this.label = "";
    }

    @Ignore
    public RequirementGroup(@NonNull String groupId, @NonNull String programId, int sortOrder,
                            @NonNull String ruleType, double creditsNeeded, String subject,
                            int minLevel, int maxLevel, String label) {
        this.groupId = groupId;
        this.programId = programId;
        this.sortOrder = sortOrder;
        this.ruleType = ruleType;
        this.creditsNeeded = creditsNeeded;
        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
        this.subject = "";
        this.label = "";
        if (subject != null) {
            this.subject = subject;
        }
        if (label != null) {
            this.label = label;
        }
    }

    @Ignore
    public RequirementGroup(@NonNull String groupId, @NonNull String programId, int sortOrder,
                            @NonNull String ruleType, double creditsNeeded, String subject,
                            int minLevel, int maxLevel, String label, int year) {
        this(groupId, programId, sortOrder, ruleType, creditsNeeded, subject, minLevel, maxLevel, label);
        this.year = year;
    }
}
