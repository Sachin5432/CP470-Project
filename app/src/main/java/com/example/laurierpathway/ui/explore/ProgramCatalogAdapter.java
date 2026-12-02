package com.example.laurierpathway.ui.explore;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.R;
import com.example.laurierpathway.data.model.Program;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProgramCatalogAdapter extends RecyclerView.Adapter<ProgramCatalogAdapter.ProgramViewHolder> {

    public interface OnProgramClickListener {
        void onProgramClick(String programId);
    }

    private final List<Program> programs = new ArrayList<>();
    private final OnProgramClickListener clickListener;
    private final DecimalFormat creditsFormat = new DecimalFormat("0.##");

    public ProgramCatalogAdapter(OnProgramClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void submitList(List<Program> items) {
        programs.clear();
        if (items != null) {
            programs.addAll(items);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProgramViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_program_card, parent, false);
        return new ProgramViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProgramViewHolder holder, int position) {
        Program program = programs.get(position);
        String unknownDepartment = holder.itemView.getContext().getString(R.string.explore_unknown_department);
        holder.title.setText(orFallback(program.title,
                holder.itemView.getContext().getString(R.string.explore_untitled_program)));
        holder.type.setText(formatType(program.type, holder.itemView.getContext()));
        holder.department.setText(holder.itemView.getContext().getString(
                R.string.explore_department_format,
                orFallback(program.department, unknownDepartment)));
        holder.credits.setText(holder.itemView.getContext().getString(
                R.string.explore_credits_format, creditsFormat.format(program.totalCreditsRequired)));
        holder.tags.setText(holder.itemView.getContext().getString(
                R.string.explore_tags_format,
                orFallback(program.tags, holder.itemView.getContext().getString(R.string.explore_no_tags))));

        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onProgramClick(program.programId);
            }
        });
    }

    @Override
    public int getItemCount() {
        return programs.size();
    }

    private String formatType(String type, android.content.Context context) {
        if (type == null) {
            return "";
        }
        switch (type.toUpperCase(Locale.ROOT)) {
            case "MINOR":
                return context.getString(R.string.explore_type_minor);
            case "OPTION":
                return context.getString(R.string.explore_type_option);
            case "CONCENTRATION":
                return context.getString(R.string.explore_type_concentration);
            default:
                return type;
        }
    }

    private String orFallback(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    public static final class ProgramViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView type;
        final TextView department;
        final TextView credits;
        final TextView tags;

        ProgramViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tv_program_title);
            type = itemView.findViewById(R.id.tv_program_type);
            department = itemView.findViewById(R.id.tv_program_department);
            credits = itemView.findViewById(R.id.tv_program_credits);
            tags = itemView.findViewById(R.id.tv_program_tags);
        }
    }
}
