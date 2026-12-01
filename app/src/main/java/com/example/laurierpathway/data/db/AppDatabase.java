package com.example.laurierpathway.data.db;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

@Database(
    entities = {
        Program.class,
        Course.class,
        ProgramCourseCrossRef.class,
        CareerOutcome.class,
        StudentCourseProgress.class,
        StudentBookmark.class
    },
    version = 1,
    exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    private static final String DB_NAME = "laurier_pathways.db";
    private static volatile AppDatabase INSTANCE;

    public abstract ProgramDao programDao();
    public abstract CourseDao courseDao();
    public abstract AnalyticsDao analyticsDao();

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            DB_NAME
                    ).fallbackToDestructiveMigration(true).build();
                }
            }
        }
        return INSTANCE;
    }
}
