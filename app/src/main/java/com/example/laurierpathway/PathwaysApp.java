package com.example.laurierpathway;

import android.app.Application;
import android.content.Context;

import com.example.laurierpathway.data.db.AppDatabase;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.data.repository.RoomPathwaysRepository;

import java.io.IOException;
import java.io.InputStream;

/**
 * Runs once when the app starts, before any screen.
 * It creates the one repository that every screen shares.
 */
public class PathwaysApp extends Application {

    private static volatile PathwaysRepository repositoryInstance;

    @Override
    public void onCreate() {
        super.onCreate();
        installCatalogSource(this);
        getRepository(this);
    }

    /**
     * Tells DatabaseSeeder how to open the CSV files in assets/.
     * This is done here so DatabaseSeeder does not need Android code and can be tested
     * with JUnit. It must run before the repository is first used.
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
                    // In rare cases a screen can start before onCreate above has run,
                    // so make sure the seeder knows where the files are.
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
