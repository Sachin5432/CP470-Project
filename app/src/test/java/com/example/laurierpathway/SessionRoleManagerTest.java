package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.laurierpathway.controller.SessionRoleManager;

import org.junit.Before;
import org.junit.Test;

public class SessionRoleManagerTest {

    private SharedPreferences mockPrefs;
    private SharedPreferences.Editor mockEditor;
    private SessionRoleManager roleManager;

    @Before
    public void setUp() {
        Context mockContext = mock(Context.class);
        mockPrefs = mock(SharedPreferences.class);
        mockEditor = mock(SharedPreferences.Editor.class);

        when(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs);
        when(mockPrefs.edit()).thenReturn(mockEditor);
        when(mockEditor.putString(anyString(), anyString())).thenReturn(mockEditor);

        roleManager = new SessionRoleManager(mockContext);
    }

    @Test
    public void verifyAdminPin_returnsTrueOnlyForPin1911() {
        assertTrue(SessionRoleManager.verifyAdminPin("1911"));
        assertTrue(SessionRoleManager.verifyAdminPin(" 1911 "));
        assertFalse(SessionRoleManager.verifyAdminPin("1234"));
        assertFalse(SessionRoleManager.verifyAdminPin(""));
        assertFalse(SessionRoleManager.verifyAdminPin(null));
    }

    @Test
    public void getRole_defaultsToStudentWhenUnset() {
        when(mockPrefs.getString(eq(SessionRoleManager.KEY_ROLE), eq(SessionRoleManager.ROLE_STUDENT)))
                .thenReturn(SessionRoleManager.ROLE_STUDENT);

        assertEquals(SessionRoleManager.ROLE_STUDENT, roleManager.getRole());
        assertFalse(roleManager.isAdmin());
    }

    @Test
    public void setRole_persistsAdminAndIsAdminReturnsTrue() {
        roleManager.setRole(SessionRoleManager.ROLE_ADMIN);
        verify(mockEditor).putString(SessionRoleManager.KEY_ROLE, SessionRoleManager.ROLE_ADMIN);
        verify(mockEditor).apply();

        when(mockPrefs.getString(eq(SessionRoleManager.KEY_ROLE), eq(SessionRoleManager.ROLE_STUDENT)))
                .thenReturn(SessionRoleManager.ROLE_ADMIN);
        assertTrue(roleManager.isAdmin());
    }

    @Test
    public void authenticateAdmin_setsAdminRoleOnlyWhenPinMatches1911() {
        assertFalse(roleManager.authenticateAdmin("0000"));
        assertTrue(roleManager.authenticateAdmin("1911"));
        verify(mockEditor).putString(SessionRoleManager.KEY_ROLE, SessionRoleManager.ROLE_ADMIN);
        verify(mockEditor).apply();
    }
}
