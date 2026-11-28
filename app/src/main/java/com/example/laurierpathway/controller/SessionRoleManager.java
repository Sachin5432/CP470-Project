package com.example.laurierpathway.controller;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionRoleManager {

    public static final String PREFS_NAME   = "laurier_pathways_session";
    public static final String KEY_ROLE     = "active_role";
    public static final String ROLE_STUDENT = "ROLE_STUDENT";
    public static final String ROLE_ADMIN   = "ROLE_ADMIN";
    public static final String ADMIN_PIN    = "1911";

    private final SharedPreferences prefs;

    public SessionRoleManager(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean verifyAdminPin(String inputPin) {
        return inputPin != null && ADMIN_PIN.equals(inputPin.trim());
    }

    public void setRole(String role) {
        prefs.edit().putString(KEY_ROLE, role).apply();
    }

    public String getRole() {
        return prefs.getString(KEY_ROLE, ROLE_STUDENT);
    }

    public boolean isAdmin() {
        return ROLE_ADMIN.equals(getRole());
    }

    public boolean authenticateAdmin(String inputPin) {
        if (verifyAdminPin(inputPin)) {
            setRole(ROLE_ADMIN);
            return true;
        }
        return false;
    }
}
