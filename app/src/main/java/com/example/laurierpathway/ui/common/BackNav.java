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
 * <p>Every screen has its own layout and its own title, so rather than editing each layout,
 * this wraps whatever {@code setContentView} installed in a column with a slim arrow bar on
 * top. The arrow does exactly what the system back gesture does, so the two can never
 * disagree.
 *
 * <p>Call it right after {@code setContentView}. Safe to call more than once.
 */
public final class BackNav {

    private BackNav() {}

    public static void install(final ComponentActivity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0
                || content.findViewById(R.id.back_bar) != null) {
            return;
        }

        View page = content.getChildAt(0);
        content.removeView(page);

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(ContextCompat.getColor(activity, R.color.surface_bg));

        View bar = LayoutInflater.from(activity).inflate(R.layout.view_back_bar, column, false);
        bar.findViewById(R.id.btn_nav_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.getOnBackPressedDispatcher().onBackPressed();
            }
        });

        column.addView(bar);
        column.addView(page, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        content.addView(column, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }
}
