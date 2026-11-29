package com.example.laurierpathway;

import android.app.Application;
import android.content.Context;

import com.example.laurierpathway.data.db.AppDatabase;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.data.repository.RoomPathwaysRepository;

import java.io.IOException;
import java.io.InputStream;

public class PathwaysApp extends Application {

    private static volatile PathwaysRepository repositoryInstance;

    @Override
    public void onCreate() {
        super.onCreate();
        installCatalogSource(this);
        getRepository(this);
    }

    /**
     * Points the seeder at the CSV catalogue in {@code assets/}.
     *
     * <p>Done here rather than inside DatabaseSeeder so the data layer stays free of
     * Android imports and remains unit-testable. Must run before the repository is built,
     * because the repository seeds on its first read.
     */
    public static void installCatalogSource(final Context context) {
        final Context appContext = context.getApplicationContext();
        DatabaseSeeder.setCatalogSource(new DatabaseSeeder.CatalogSource() {
            @Override
            public InputStream open(String fileName) throws IOException {
                return appContext.getAssets().open(fileName);
            }
        });
    }

    public static PathwaysRepository getRepository(Context context) {
        if (repositoryInstance == null) {
            synchronized (PathwaysApp.class) {
                if (repositoryInstance == null) {
                    // Defensive: if an Activity is reached before onCreate ran (process
                    // restart edge cases, instrumentation), make sure the seeder has a source.
                    if (DatabaseSeeder.getCatalogSource() == null) {
                        installCatalogSource(context);
                    }
                    AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
                    repositoryInstance = new RoomPathwaysRepository(db);
                }
            }
        }
        return repositoryInstance;
    }
}
