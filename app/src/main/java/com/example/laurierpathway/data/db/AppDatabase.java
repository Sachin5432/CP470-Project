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
import com.example.laurierpathway.data.model.QuizAttempt;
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
        RequirementGroupCourse.class,
        QuizAttempt.class
    },
    version = 4,
    exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    private static final String DB_NAME = "laurier_pathways.db";
    private static volatile AppDatabase INSTANCE;

    public abstract ProgramDao programDao();
    public abstract CourseDao courseDao();
    public abstract AnalyticsDao analyticsDao();
    public abstract RequirementDao requirementDao();
    public abstract QuizAttemptDao quizAttemptDao();

    /**
     * Upgrade from version 1 to 2: adds the two Degree Path Planner tables.
     * Nothing else changes, so the student's progress and bookmarks are kept.
     * The SQL must match the RequirementGroup and RequirementGroupCourse classes exactly,
     * because Room checks the tables when the database opens.
     * The new tables start empty. The repository fills them the first time it is used.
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
     * Upgrade from version 2 to 3: requirement groups get a "year" column, because honours
     * majors are laid out year by year. The requirement tables are then emptied so the
     * repository loads them again (now with the majors). Student data is kept.
     */
    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `requirement_groups` ADD COLUMN `year` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("DELETE FROM `requirement_group_courses`");
            db.execSQL("DELETE FROM `requirement_groups`");
        }
    };

    /**
     * Upgrade from version 3 to 4: adds the quiz_attempts table, where every finished quiz
     * is saved for the admin dashboard. Nothing else changes, so all student data is kept.
     * Without this, the fallback below would delete the whole database on upgrade.
     */
    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `quiz_attempts` ("
                    + "`attemptId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`takenAt` INTEGER NOT NULL, `responses` TEXT NOT NULL, "
                    + "`tagScores` TEXT NOT NULL, `topProgramIds` TEXT NOT NULL, "
                    + "`topScores` TEXT NOT NULL, `source` TEXT NOT NULL)");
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    // If a future version has no upgrade step, start a fresh database.
                    // The seeder loads the catalogue again from assets.
                    .fallbackToDestructiveMigration(true)
                    .build();
                }
            }
        }
        return INSTANCE;
    }
}
