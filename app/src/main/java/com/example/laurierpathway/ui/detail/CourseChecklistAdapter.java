package com.example.laurierpathway.ui.detail;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.R;
import com.example.laurierpathway.data.model.Course;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Displays program courses and reports checkbox changes for Room persistence. */
public final class CourseChecklistAdapter
        extends RecyclerView.Adapter<CourseChecklistAdapter.CourseViewHolder> {

    public interface Listener {
        void onCourseChecked(String courseCode, boolean completed);
    }

    private final Listener listener;
    private final List<Course> courses = new ArrayList<>();
    private final Set<String> completedCodes = new HashSet<>();

    public CourseChecklistAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitData(List<Course> newCourses, Set<String> completed) {
        courses.clear();
        completedCodes.clear();
        if (newCourses != null) {
            courses.addAll(newCourses);
        }
        if (completed != null) {
            completedCodes.addAll(completed);
        }
        notifyDataSetChanged();
    }

    /** Restores the checkbox after a save failure or applies an accepted change. */
    public void setCourseCompleted(String courseCode, boolean completed) {
        if (completed) {
            completedCodes.add(courseCode);
        } else {
            completedCodes.remove(courseCode);
        }
        for (int i = 0; i < courses.size(); i++) {
            if (courseCode.equals(courses.get(i).courseCode)) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    @NonNull
    @Override
    public CourseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_course_checklist, parent, false);
        return new CourseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CourseViewHolder holder, int position) {
        Course course = courses.get(position);
        holder.courseCode.setText(course.courseCode);
        holder.courseTitle.setText(course.title == null ? "" : course.title);

        holder.completed.setOnCheckedChangeListener(null);
        holder.completed.setChecked(completedCodes.contains(course.courseCode));
        holder.completed.setOnCheckedChangeListener((button, checked) -> {
            if (listener != null) {
                listener.onCourseChecked(course.courseCode, checked);
            }
        });
    }

    @Override
    public int getItemCount() {
        return courses.size();
    }

    static final class CourseViewHolder extends RecyclerView.ViewHolder {
        final CheckBox completed;
        final TextView courseCode;
        final TextView courseTitle;

        CourseViewHolder(@NonNull View itemView) {
            super(itemView);
            completed = itemView.findViewById(R.id.cb_course_completed);
            courseCode = itemView.findViewById(R.id.tv_checklist_course_code);
            courseTitle = itemView.findViewById(R.id.tv_checklist_course_title);
        }
    }
}
