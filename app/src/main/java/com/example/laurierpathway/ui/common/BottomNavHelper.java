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
import com.example.laurierpathway.ui.quiz.QuizActivity;

public final class BottomNavHelper {

    public static final int TAB_HOME = 0;
    public static final int TAB_EXPLORE = 1;
    public static final int TAB_QUIZ = 2;

    /** Kept for source compatibility with the retired program picker screen. */
    @Deprecated
    public static final int TAB_PLANNER = 3;

    private BottomNavHelper() { }

    public static void applySystemBarInsets(Activity activity) {
        View content = activity.findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        ViewCompat.setOnApplyWindowInsetsListener(content, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    public static void setup(Activity activity, int activeTab) {
        applySystemBarInsets(activity);

        View home = activity.findViewById(R.id.nav_tab_home);
        View explore = activity.findViewById(R.id.nav_tab_explore);
        View quiz = activity.findViewById(R.id.nav_tab_quiz);
        TextView homeLabel = activity.findViewById(R.id.nav_label_home);
        TextView exploreLabel = activity.findViewById(R.id.nav_label_explore);
        TextView quizLabel = activity.findViewById(R.id.nav_label_quiz);

        if (home == null || explore == null || quiz == null) {
            return;
        }

        int activeColor = ContextCompat.getColor(activity, R.color.laurier_purple);
        int inactiveColor = ContextCompat.getColor(activity, R.color.on_surface_variant);
        setLabelColor(homeLabel, activeTab == TAB_HOME, activeColor, inactiveColor);
        setLabelColor(exploreLabel, activeTab == TAB_EXPLORE, activeColor, inactiveColor);
        setLabelColor(quizLabel, activeTab == TAB_QUIZ, activeColor, inactiveColor);

        home.setOnClickListener(view -> {
            if (activeTab != TAB_HOME) {
                navigate(activity, DashboardActivity.class);
            }
        });
        explore.setOnClickListener(view -> {
            if (activeTab != TAB_EXPLORE) {
                navigate(activity, ExploreActivity.class);
            }
        });
        quiz.setOnClickListener(view -> {
            if (activeTab != TAB_QUIZ) {
                navigate(activity, QuizActivity.class);
            }
        });
    }

    private static void setLabelColor(TextView label, boolean active, int activeColor, int inactiveColor) {
        if (label != null) {
            label.setTextColor(active ? activeColor : inactiveColor);
        }
    }

    private static void navigate(Activity current, Class<? extends Activity> target) {
        Intent intent = new Intent(current, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        current.startActivity(intent);
        current.overridePendingTransition(0, 0);
    }
}
