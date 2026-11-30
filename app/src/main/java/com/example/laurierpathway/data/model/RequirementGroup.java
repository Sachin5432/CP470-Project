package com.example.laurierpathway.data.model;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * One requirement rule inside a program.
 *
 * A program's checklist is a list of these. Each group is satisfied independently,
 * and the sum of every group's creditsNeeded equals the program's
 * totalCreditsRequired (enforced by DatabaseSeeder on load).
 *
 * ruleType is one of the four RULE_* constants. There are deliberately only four:
 * every requirement in the Laurier calendar for a minor/option/concentration fits
 * one of them, and none of them needs a prerequisite graph.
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

    /** One named course must be completed. Course list holds exactly one code. */
    public static final String RULE_REQUIRED = "REQUIRED";
    /** Any one course from the course list satisfies this group. */
    public static final String RULE_ONE_OF = "ONE_OF";
    /** creditsNeeded credits drawn from the explicit course list. */
    public static final String RULE_CREDITS_FROM_LIST = "CREDITS_FROM_LIST";
    /** creditsNeeded credits from any course in subject, within the level window. */
    public static final String RULE_CREDITS_FROM_SUBJECT = "CREDITS_FROM_SUBJECT";
    /**
     * creditsNeeded credits from <i>any</i> course (a major's free electives). {@code subject}
     * holds the major's own subjects, used only to suggest related courses.
     */
    public static final String RULE_ELECTIVE = "ELECTIVE";

    /** Program type for an honours degree major. Minors, options and concentrations keep theirs. */
    public static final String TYPE_MAJOR = "MAJOR";

    @PrimaryKey
    @NonNull
    public String groupId;

    @NonNull
    public String programId;

    /** Display order within the program. */
    public int sortOrder;

    @NonNull
    public String ruleType;

    /** Credits this group demands. Always > 0. */
    public double creditsNeeded;

    /**
     * For RULE_CREDITS_FROM_SUBJECT: one or more subject prefixes separated by '|',
     * e.g. "CP" or "MA|ST". Empty for the other rule types.
     */
    public String subject;

    /** Inclusive lower bound on course number, e.g. 200 for senior. 0 means no bound. */
    public int minLevel;

    /** Inclusive upper bound, e.g. 199 to mean 100-level only. 0 means no bound. */
    public int maxLevel;

    /** Human-readable row title shown in the checklist. */
    public String label;

    /**
     * The year of the degree this requirement belongs to in the calendar's recommended
     * schedule (1..4), or 0 when it can be met in any year. Minors are all 0.
     */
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
        this.subject = subject != null ? subject : "";
        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
        this.label = label != null ? label : "";
    }

    @Ignore
    public RequirementGroup(@NonNull String groupId, @NonNull String programId, int sortOrder,
                            @NonNull String ruleType, double creditsNeeded, String subject,
                            int minLevel, int maxLevel, String label, int year) {
        this(groupId, programId, sortOrder, ruleType, creditsNeeded, subject, minLevel, maxLevel, label);
        this.year = year;
    }
}
