package com.example.laurierpathway.ui.planner;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The list of programs on the Planner tab, with the student's progress in each one. */
public class ProgramPickerAdapter extends RecyclerView.Adapter<ProgramPickerAdapter.Holder> {

    /** ProgramPickerActivity implements this to hear when a program is tapped. */
    public interface Listener {
        void onProgramPicked(Program program);
    }

    private final Listener listener;

    /** Every program. */
    private final List<Program> allPrograms = new ArrayList<>();

    /** The programs that match the current search. */
    private final List<Program> shownPrograms = new ArrayList<>();

    /** The student's progress, by program id. */
    private Map<String, ProgramProgress> progressById;

    /** How many students are in each program (from the Registrar's Report), by program id. */
    private Map<String, Integer> studentCounts = new HashMap<>();

    public ProgramPickerAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setData(List<Program> programs, Map<String, ProgramProgress> progressById,
                        Map<String, Integer> studentCounts) {
        allPrograms.clear();
        if (programs != null) {
            allPrograms.addAll(programs);
        }
        this.progressById = progressById;
        if (studentCounts != null) {
            this.studentCounts = studentCounts;
        }
    }

    /**
     * Shows only the programs that match.
     *
     * @param searchText matched against the title, department and id (any case)
     * @param type       "MAJOR", "MINOR", "OPTION", "CONCENTRATION", or null for all
     * @return how many programs are showing
     */
    public int filter(String searchText, String type) {
        String search = "";
        if (searchText != null) {
            search = searchText.trim().toLowerCase();
        }

        shownPrograms.clear();
        for (Program program : allPrograms) {
            if (type != null && !type.equals(program.type)) {
                continue;
            }
            boolean matchesSearch = search.isEmpty()
                    || containsText(program.title, search)
                    || containsText(program.department, search)
                    || containsText(program.programId, search);
            if (matchesSearch) {
                shownPrograms.add(program);
            }
        }
        notifyDataSetChanged();
        return shownPrograms.size();
    }

    private static boolean containsText(String text, String search) {
        if (text == null) {
            return false;
        }
        return text.toLowerCase().contains(search);
    }

    @Override
    public int getItemCount() {
        return shownPrograms.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_program_pick, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final Program program = shownPrograms.get(position);
        Context context = holder.itemView.getContext();

        String type = "";
        if (program.type != null) {
            type = program.type;
        }
        String credits = RequirementText.credits(program.totalCreditsRequired);
        Integer students = studentCounts.get(program.programId);
        if (students != null && students > 0) {
            holder.type.setText(context.getString(R.string.planner_type_with_students,
                    type, credits, EnrollmentStats.withCommas(students)));
        } else {
            holder.type.setText(context.getString(R.string.planner_detail_type, type, credits));
        }

        if (program.title != null) {
            holder.title.setText(program.title);
        } else {
            holder.title.setText(program.programId);
        }

        if (program.department != null) {
            holder.department.setText(program.department);
        } else {
            holder.department.setText("");
        }

        ProgramProgress progress = null;
        if (progressById != null) {
            progress = progressById.get(program.programId);
        }

        if (progress == null || !progress.requirementsVerified) {
            holder.progressBar.setVisibility(View.GONE);
            holder.progress.setText(R.string.picker_no_checklist);
        } else {
            holder.progressBar.setVisibility(View.VISIBLE);
            holder.progressBar.setProgress(progress.percent());
            holder.progress.setText(context.getString(R.string.picker_progress,
                    RequirementText.credits(progress.creditsEarned),
                    RequirementText.credits(progress.creditsRequired),
                    progress.groupsComplete, progress.groupsTotal));
        }

        holder.itemView.setOnClickListener(v -> listener.onProgramPicked(program));
    }

    /** The views in one program card. */
    static class Holder extends RecyclerView.ViewHolder {
        final TextView type;
        final TextView title;
        final TextView department;
        final TextView progress;
        final ProgressBar progressBar;

        Holder(View view) {
            super(view);
            type = view.findViewById(R.id.tv_pick_type);
            title = view.findViewById(R.id.tv_pick_title);
            department = view.findViewById(R.id.tv_pick_department);
            progress = view.findViewById(R.id.tv_pick_progress);
            progressBar = view.findViewById(R.id.pb_pick);
        }
    }
}
