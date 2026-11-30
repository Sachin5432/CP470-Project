package com.example.laurierpathway.ui.common;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.laurierpathway.R;
import com.example.laurierpathway.ui.dashboard.DashboardActivity;
import com.example.laurierpathway.ui.explore.ExploreActivity;
import com.example.laurierpathway.ui.planner.ProgramPickerActivity;
import com.example.laurierpathway.ui.quiz.QuizActivity;

/** Sets up the bottom tab bar (Home, Explore, Quiz, Planner) on a screen. */
public final class BottomNavHelper {

    public static final int TAB_HOME    = 0;
    public static final int TAB_EXPLORE = 1;
    public static final int TAB_QUIZ    = 2;
    public static final int TAB_PLANNER = 3;

    private BottomNavHelper() {
        // Only static methods, so no objects are needed.
    }

    /** The colour for a tab's label: purple if it is the current tab, grey if not. */
    private static int tabColor(int activeTab, int tab, int activeColor, int inactiveColor) {
        if (activeTab == tab) {
            return activeColor;
        }
        return inactiveColor;
    }

    public static void applySystemBarInsets(Activity activity) {
        View content = activity.findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    public static void setup(final Activity activity, int activeTab) {
        applySystemBarInsets(activity);
        View tabHome = activity.findViewById(R.id.nav_tab_home);
        View tabExplore = activity.findViewById(R.id.nav_tab_explore);
        View tabQuiz = activity.findViewById(R.id.nav_tab_quiz);

        TextView labelHome = activity.findViewById(R.id.nav_label_home);
        TextView labelExplore = activity.findViewById(R.id.nav_label_explore);
        TextView labelQuiz = activity.findViewById(R.id.nav_label_quiz);
        View tabPlanner = activity.findViewById(R.id.nav_tab_planner);
        TextView labelPlanner = activity.findViewById(R.id.nav_label_planner);

        if (tabHome == null || tabExplore == null || tabQuiz == null) {
            return;
        }

        int activeColor = ContextCompat.getColor(activity, R.color.laurier_purple);
        int inactiveColor = ContextCompat.getColor(activity, R.color.on_surface_variant);

        if (labelHome != null) {
            labelHome.setTextColor(tabColor(activeTab, TAB_HOME, activeColor, inactiveColor));
        }
        if (labelExplore != null) {
            labelExplore.setTextColor(tabColor(activeTab, TAB_EXPLORE, activeColor, inactiveColor));
        }
        if (labelQuiz != null) {
            labelQuiz.setTextColor(tabColor(activeTab, TAB_QUIZ, activeColor, inactiveColor));
        }
        if (labelPlanner != null) {
            labelPlanner.setTextColor(tabColor(activeTab, TAB_PLANNER, activeColor, inactiveColor));
        }

        tabHome.setOnClickListener(v -> {
            if (activeTab != TAB_HOME) {
                navigateWithoutStackThrashing(activity, DashboardActivity.class);
            }
        });

        tabExplore.setOnClickListener(v -> {
            if (activeTab != TAB_EXPLORE) {
                navigateWithoutStackThrashing(activity, ExploreActivity.class);
            }
        });

        tabQuiz.setOnClickListener(v -> {
            if (activeTab != TAB_QUIZ) {
                navigateWithoutStackThrashing(activity, QuizActivity.class);
            }
        });

        // The Planner tab opens the program list, so the quiz is not needed first.
        if (tabPlanner != null) {
            tabPlanner.setOnClickListener(v -> {
                if (activeTab != TAB_PLANNER) {
                    navigateWithoutStackThrashing(activity, ProgramPickerActivity.class);
                }
            });
        }
    }

    private static void navigateWithoutStackThrashing(Activity current, Class<? extends Activity> target) {
        Intent intent = new Intent(current, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        current.startActivity(intent);
        current.overridePendingTransition(0, 0);
    }
}
