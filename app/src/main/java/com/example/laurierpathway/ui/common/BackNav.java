package com.example.laurierpathway.ui.common;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.activity.ComponentActivity;
import androidx.core.content.ContextCompat;

import com.example.laurierpathway.R;

/**
 * Puts a back arrow at the top of a screen.
 *
 * Instead of adding the arrow to every layout file, this takes the screen's layout and
 * places it under a small bar with the arrow. The arrow does the same thing as the
 * phone's back button.
 *
 * Call it right after setContentView. Calling it twice does nothing the second time.
 */
public final class BackNav {

    private BackNav() {
        // Only static methods, so no objects are needed.
    }

    public static void install(final ComponentActivity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) {
            return;   // nothing to wrap
        }
        if (content.findViewById(R.id.back_bar) != null) {
            return;   // the back bar is already there
        }

        View page = content.getChildAt(0);
        content.removeView(page);

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(ContextCompat.getColor(activity, R.color.surface_bg));

        View bar = LayoutInflater.from(activity).inflate(R.layout.view_back_bar, column, false);
        View backArrow = bar.findViewById(R.id.btn_nav_back);
        backArrow.setOnClickListener(v -> activity.getOnBackPressedDispatcher().onBackPressed());

        column.addView(bar);
        column.addView(page, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        content.addView(column, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }
}
