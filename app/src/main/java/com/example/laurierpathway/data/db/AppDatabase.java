package com.example.laurierpathway.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.model.RequirementGroupCourse;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

@Database(
    entities = {
        Program.class,
        Course.class,
        ProgramCourseCrossRef.class,
        CareerOutcome.class,
        StudentCourseProgress.class,
        StudentBookmark.class,
        RequirementGroup.class,
        RequirementGroupCourse.class
    },
    version = 3,
    exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    private static final String DB_NAME = "laurier_pathways.db";
    private static volatile AppDatabase INSTANCE;

    public abstract ProgramDao programDao();
    public abstract CourseDao courseDao();
    public abstract AnalyticsDao analyticsDao();
    public abstract RequirementDao requirementDao();

    /**
     * v1 to v2: adds the Degree Path Planner tables. Purely additive - nothing existing
     * changes shape, so the student's progress and bookmarks survive the upgrade.
     *
     * <p>The SQL matches what Room generates for {@link RequirementGroup} and
     * {@link RequirementGroupCourse} exactly, foreign keys included; Room validates the
     * migrated tables against the entities on open and would reject a mismatch.
     *
     * <p>The new tables start empty. The repository notices that on first use and loads
     * the requirement data without touching the rest of the database.
     */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `requirement_groups` ("
                    + "`groupId` TEXT NOT NULL, `programId` TEXT NOT NULL, "
                    + "`sortOrder` INTEGER NOT NULL, `ruleType` TEXT NOT NULL, "
                    + "`creditsNeeded` REAL NOT NULL, `subject` TEXT, "
                    + "`minLevel` INTEGER NOT NULL, `maxLevel` INTEGER NOT NULL, `label` TEXT, "
                    + "PRIMARY KEY(`groupId`), "
                    + "FOREIGN KEY(`programId`) REFERENCES `programs`(`programId`) "
                    + "ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_requirement_groups_programId` "
                    + "ON `requirement_groups` (`programId`)");
            db.execSQL("CREATE TABLE IF NOT EXISTS `requirement_group_courses` ("
                    + "`groupId` TEXT NOT NULL, `courseCode` TEXT NOT NULL, "
                    + "PRIMARY KEY(`groupId`, `courseCode`), "
                    + "FOREIGN KEY(`groupId`) REFERENCES `requirement_groups`(`groupId`) "
                    + "ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_requirement_group_courses_groupId` "
                    + "ON `requirement_group_courses` (`groupId`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_requirement_group_courses_courseCode` "
                    + "ON `requirement_group_courses` (`courseCode`)");
        }
    };

    /**
     * v2 to v3: requirement groups gain a {@code year} (honours majors are laid out year by
     * year). Additive, then the requirement tables are emptied so the repository's top-up
     * reloads them - now including the majors - on first use. Student progress, bookmarks
     * and analytics are untouched.
     */
    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `requirement_groups` ADD COLUMN `year` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("DELETE FROM `requirement_group_courses`");
            db.execSQL("DELETE FROM `requirement_groups`");
        }
    };

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            DB_NAME
                    )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    // Safety net for any future version without a written migration; the
                    // seeder rebuilds the catalogue from assets either way.
                    .fallbackToDestructiveMigration(true)
                    .build();
                }
            }
        }
        return INSTANCE;
    }
}
