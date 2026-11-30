package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.laurierpathway.data.db.AppDatabase;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.RoomPathwaysRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Degree Path Planner against a real Room database on the device:
 * the v1 to v2 migration, and seeding the shipped requirement assets.
 */
@RunWith(AndroidJUnit4.class)
public class PlannerDatabaseTest {

    private static final String MIGRATION_DB = "planner-migration-test.db";
    private static final Executor DIRECT = Runnable::run;

    /** Exactly what Room generated for version 1 (AppDatabase_Impl.createAllTables). */
    private static final String[] V1_SCHEMA = {
        "CREATE TABLE IF NOT EXISTS `programs` (`programId` TEXT NOT NULL, `title` TEXT, `type` TEXT, `department` TEXT, `description` TEXT, `tags` TEXT, `totalCreditsRequired` REAL NOT NULL, `viewCount` INTEGER NOT NULL, `recommendCount` INTEGER NOT NULL, `bookmarkCount` INTEGER NOT NULL, PRIMARY KEY(`programId`))",
        "CREATE TABLE IF NOT EXISTS `courses` (`courseCode` TEXT NOT NULL, `title` TEXT, `credits` REAL NOT NULL, PRIMARY KEY(`courseCode`))",
        "CREATE TABLE IF NOT EXISTS `program_course_cross_ref` (`programId` TEXT NOT NULL, `courseCode` TEXT NOT NULL, `isRequired` INTEGER NOT NULL, PRIMARY KEY(`programId`, `courseCode`), FOREIGN KEY(`programId`) REFERENCES `programs`(`programId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`courseCode`) REFERENCES `courses`(`courseCode`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_program_course_cross_ref_programId` ON `program_course_cross_ref` (`programId`)",
        "CREATE INDEX IF NOT EXISTS `index_program_course_cross_ref_courseCode` ON `program_course_cross_ref` (`courseCode`)",
        "CREATE TABLE IF NOT EXISTS `career_outcomes` (`outcomeId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `programId` TEXT NOT NULL, `jobTitle` TEXT, `industry` TEXT, FOREIGN KEY(`programId`) REFERENCES `programs`(`programId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_career_outcomes_programId` ON `career_outcomes` (`programId`)",
        "CREATE TABLE IF NOT EXISTS `student_course_progress` (`courseCode` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`courseCode`), FOREIGN KEY(`courseCode`) REFERENCES `courses`(`courseCode`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE TABLE IF NOT EXISTS `student_bookmarks` (`programId` TEXT NOT NULL, `bookmarkedAt` INTEGER NOT NULL, PRIMARY KEY(`programId`), FOREIGN KEY(`programId`) REFERENCES `programs`(`programId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
        "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '4eaa4b9eaf4668041687a17659edb70c')"
    };

    private Context context;
    private AppDatabase db;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        final Context app = context.getApplicationContext();
        DatabaseSeeder.setCatalogSource(fileName -> app.getAssets().open(fileName));
        context.deleteDatabase(MIGRATION_DB);
    }

    @After
    public void tearDown() {
        if (db != null) db.close();
        context.deleteDatabase(MIGRATION_DB);
    }

    private static long count(AppDatabase db, String sql) {
        try (Cursor c = db.getOpenHelper().getReadableDatabase().query(sql)) {
            c.moveToFirst();
            return c.getLong(0);
        }
    }

    private static ProgramProgress progress(RoomPathwaysRepository repo, String programId) {
        AtomicReference<ProgramProgress> ref = new AtomicReference<>();
        AtomicReference<Exception> err = new AtomicReference<>();
        repo.getProgramProgress(programId, new DataCallback<ProgramProgress>() {
            @Override public void onSuccess(ProgramProgress result) { ref.set(result); }
            @Override public void onError(Exception e) { err.set(e); }
        });
        if (err.get() != null) throw new AssertionError(err.get());
        return ref.get();
    }

    private RoomPathwaysRepository repository(AppDatabase db) {
        return new RoomPathwaysRepository(db.programDao(), db.courseDao(), db.analyticsDao(),
                db.requirementDao(), DIRECT, DIRECT);
    }

    // ------------------------------------------------------------ migration

    /**
     * Builds a real version-1 database holding a student's progress and a bookmark, opens it
     * with the v2 app (no destructive fallback, so a bad migration fails the test), and
     * checks the planner tables exist, the student's data survived, and the requirement
     * top-up then fills the planner without disturbing it.
     */
    @Test
    public void migratingFromVersionOneKeepsStudentDataAndThePlannerFillsIn() {
        SQLiteDatabase v1 = SQLiteDatabase.openOrCreateDatabase(
                context.getDatabasePath(MIGRATION_DB), null);
        for (String sql : V1_SCHEMA) v1.execSQL(sql);
        v1.execSQL("INSERT INTO programs VALUES('MINOR_COMPUTER_SCIENCE','Computer Science Minor',"
                + "'MINOR','PCS','Desc','TECH,DATA',3.0,7,3,1)");
        v1.execSQL("INSERT INTO programs VALUES('OPT_DATA_ANALYTICS','Data Analytics Option',"
                + "'OPTION','DS','Desc','DATA,TECH',2.0,5,2,1)");
        v1.execSQL("INSERT INTO courses VALUES('CP104','Introduction to Programming',0.5)");
        v1.execSQL("INSERT INTO courses VALUES('CP164','Data Structures I',0.5)");
        v1.execSQL("INSERT INTO student_course_progress VALUES('CP104',1,1)");
        v1.execSQL("INSERT INTO student_course_progress VALUES('CP164',1,1)");
        v1.execSQL("INSERT INTO student_bookmarks VALUES('OPT_DATA_ANALYTICS',1)");
        v1.setVersion(1);
        v1.close();

        db = Room.databaseBuilder(context, AppDatabase.class, MIGRATION_DB)
                .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
                .build();

        // Opening runs both migrations and Room's schema validation against the v3 entities
        // (including requirement_groups.year with its DEFAULT 0).
        assertEquals(3, db.getOpenHelper().getWritableDatabase().getVersion());
        assertEquals(0, count(db, "SELECT COUNT(*) FROM requirement_groups"));
        assertEquals(2, count(db, "SELECT COUNT(*) FROM student_course_progress"));
        assertEquals(1, count(db, "SELECT COUNT(*) FROM student_bookmarks"));

        // First repository use notices the empty requirement tables and tops them up.
        ProgramProgress cs = progress(repository(db), "MINOR_COMPUTER_SCIENCE");

        // The top-up adds the programs this old database lacks (including the honours
        // majors), so every program's requirements load.
        assertEquals(128, count(db, "SELECT COUNT(*) FROM programs"));
        assertEquals(1373, count(db, "SELECT COUNT(*) FROM requirement_groups"));
        assertTrue("majors carry their year",
                count(db, "SELECT COUNT(*) FROM requirement_groups WHERE year > 0") > 0);
        assertEquals("student progress must survive the top-up",
                2, count(db, "SELECT COUNT(*) FROM student_course_progress"));
        assertEquals("bookmark must survive the top-up",
                1, count(db, "SELECT COUNT(*) FROM student_bookmarks"));
        assertTrue("missing catalogue courses were added", count(db, "SELECT COUNT(*) FROM courses") > 2000);

        Program da = db.programDao().getProgramByIdSync("OPT_DATA_ANALYTICS");
        assertEquals("real credit total replaced the placeholder", 5.0, da.totalCreditsRequired, 1e-9);
        assertEquals("analytics counters untouched", 5, da.viewCount);

        assertNotNull(cs);
        assertTrue(cs.requirementsVerified);
        assertEquals(1.0, cs.creditsEarned, 1e-9);   // CP104 + CP164, carried over from v1
    }

    // ------------------------------------------------------------ seeding

    @Test
    public void seedingTheShippedAssetsLoadsEveryRequirement() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase.class).build();
        DatabaseSeeder.seed(db);

        assertEquals(128, count(db, "SELECT COUNT(*) FROM programs"));
        assertEquals(80, count(db, "SELECT COUNT(*) FROM programs WHERE type = 'MAJOR'"));
        assertEquals(2357, count(db, "SELECT COUNT(*) FROM courses"));
        assertEquals(1373, db.requirementDao().countAllGroups());
        assertEquals(1738, db.requirementDao().countAllGroupCourses());

        // The Honours BSc Computer Science major is in the planner, year by year.
        ProgramProgress major = progress(repository(db), "MAJ_HBSC_COMPUTER_SCIENCE");
        assertTrue(major.requirementsVerified);
        assertEquals(20.0, major.creditsRequired, 1e-9);

        // The demo student (CP104, CP164, MA122) is 1.0 of 3.0 into the CS minor.
        ProgramProgress cs = progress(repository(db), "MINOR_COMPUTER_SCIENCE");
        assertEquals(3.0, cs.creditsRequired, 1e-9);
        assertEquals(1.0, cs.creditsEarned, 1e-9);
        assertEquals(4, cs.groupsTotal);
        assertTrue(cs.unusedCompleted.contains("MA122"));

        List<Program> all = db.programDao().getAllProgramsSync();
        int unverified = 0;
        for (Program p : all) {
            if (db.requirementDao().countGroups(p.programId) == 0) unverified++;
        }
        assertEquals("the four programs the calendar does not have", 4, unverified);
    }
}
