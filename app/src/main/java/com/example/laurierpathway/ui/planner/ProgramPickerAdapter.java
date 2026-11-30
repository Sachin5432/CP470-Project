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
import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Programs in the Degree Path Planner picker, with the student's progress in each. */
public class ProgramPickerAdapter extends RecyclerView.Adapter<ProgramPickerAdapter.Holder> {

    public interface Listener {
        void onProgramPicked(Program program);
    }

    private final Listener listener;
    private final List<Program> all = new ArrayList<>();
    private final List<Program> shown = new ArrayList<>();
    private Map<String, ProgramProgress> progress;

    public ProgramPickerAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setData(List<Program> programs, Map<String, ProgramProgress> progress) {
        all.clear();
        if (programs != null) all.addAll(programs);
        this.progress = progress;
    }

    /**
     * Applies the search text and type filter.
     *
     * @param query matched case-insensitively against title, department and id
     * @param type  "MINOR", "OPTION", "CONCENTRATION", or null for all
     * @return how many programs are shown
     */
    public int filter(String query, String type) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Program p : all) {
            if (type != null && !type.equals(p.type)) continue;
            if (!q.isEmpty() && !contains(p.title, q) && !contains(p.department, q)
                    && !contains(p.programId, q)) {
                continue;
            }
            shown.add(p);
        }
        notifyDataSetChanged();
        return shown.size();
    }

    private static boolean contains(String haystack, String needle) {
        return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needle);
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_program_pick, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        final Program p = shown.get(position);
        Context ctx = h.itemView.getContext();
        h.type.setText(ctx.getString(R.string.planner_detail_type,
                p.type == null ? "" : p.type, RequirementText.credits(p.totalCreditsRequired)));
        h.title.setText(p.title == null ? p.programId : p.title);
        h.department.setText(p.department == null ? "" : p.department);

        ProgramProgress pp = progress == null ? null : progress.get(p.programId);
        if (pp == null || !pp.requirementsVerified) {
            h.bar.setVisibility(View.GONE);
            h.progress.setText(R.string.picker_no_checklist);
        } else {
            h.bar.setVisibility(View.VISIBLE);
            h.bar.setProgress(pp.percent());
            h.progress.setText(ctx.getString(R.string.picker_progress,
                    RequirementText.credits(pp.creditsEarned), RequirementText.credits(pp.creditsRequired),
                    pp.groupsComplete, pp.groupsTotal));
        }
        h.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onProgramPicked(p);
            }
        });
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView type, title, department, progress;
        final ProgressBar bar;

        Holder(View v) {
            super(v);
            type       = v.findViewById(R.id.tv_pick_type);
            title      = v.findViewById(R.id.tv_pick_title);
            department = v.findViewById(R.id.tv_pick_department);
            progress   = v.findViewById(R.id.tv_pick_progress);
            bar        = v.findViewById(R.id.pb_pick);
        }
    }
}
