package com.example.laurierpathway;

import android.app.Application;
import android.content.Context;

import com.example.laurierpathway.data.db.AppDatabase;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.data.repository.RoomPathwaysRepository;

public class PathwaysApp extends Application {

    private static volatile PathwaysRepository repositoryInstance;

    @Override
    public void onCreate() {
        super.onCreate();
        getRepository(this);
    }

    public static PathwaysRepository getRepository(Context context) {
        if (repositoryInstance == null) {
            synchronized (PathwaysApp.class) {
                if (repositoryInstance == null) {
                    AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
                    repositoryInstance = new RoomPathwaysRepository(db);
                }
            }
        }
        return repositoryInstance;
    }
}
