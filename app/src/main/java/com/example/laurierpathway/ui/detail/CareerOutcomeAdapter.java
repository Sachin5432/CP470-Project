package com.example.laurierpathway.ui.detail;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.R;
import com.example.laurierpathway.data.model.CareerOutcome;

import java.util.ArrayList;
import java.util.List;

/** The career outcome cards (job title and industry) on the program detail screen (Issue #8). */
public class CareerOutcomeAdapter extends RecyclerView.Adapter<CareerOutcomeAdapter.ViewHolder> {

    private final List<CareerOutcome> outcomes = new ArrayList<>();

    public void setData(List<CareerOutcome> newOutcomes) {
        outcomes.clear();
        if (newOutcomes != null) {
            outcomes.addAll(newOutcomes);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_career_outcome, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CareerOutcome outcome = outcomes.get(position);
        holder.jobTitle.setText(outcome.jobTitle);
        holder.industry.setText(outcome.industry);
    }

    @Override
    public int getItemCount() {
        return outcomes.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView jobTitle;
        final TextView industry;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            jobTitle = itemView.findViewById(R.id.tv_career_job_title);
            industry = itemView.findViewById(R.id.tv_career_industry);
        }
    }
}
