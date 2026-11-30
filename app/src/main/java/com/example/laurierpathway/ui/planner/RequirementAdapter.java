package com.example.laurierpathway.ui.planner;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.ProgressCalculator;
import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.CourseRequirements;
import com.example.laurierpathway.data.model.GroupProgress;
import com.example.laurierpathway.data.model.PlannerData;
import com.example.laurierpathway.data.model.ProgramNote;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.RequirementGroup;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * RecyclerView adapter for the Degree Path Planner.
 *
 * <p>Items are requirement rows, section headers, a calendar-notes footer and a "not counted
 * toward this program" footer. A row's own checkbox is read-only - a requirement is satisfied
 * by courses, not ticked. Tapping a row expands it into one checkbox per course; under each
 * course the calendar's prerequisites, co-requisites and exclusions are shown.
 *
 * <p><b>Majors.</b> An honours major is laid out year by year, so the all-years view is
 * split under Year 1..4 headings. Choosing a year shows that year's major requirements first,
 * then its electives (related courses in the major's subjects that the major does not
 * require), then any-year requirements that a course of that year can help with.
 *
 * <p><b>Within any course list</b> the courses the program names (its required courses) come
 * before the rest, after the ones already counting here.
 */
public class RequirementAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /** Receives taps on the per-course checkboxes and on row headers. */
    public interface Listener {
        void onCourseToggled(String courseCode, boolean completed);
        void onRowToggled(String groupId);
    }

    private static final int TYPE_ROW = 0;
    private static final int TYPE_FOOTER = 1;
    private static final int TYPE_HEADER = 2;
    private static final int TYPE_NOTES = 3;

    /** A section heading in the list. */
    private static final class Header {
        final String text;
        Header(String text) { this.text = text; }
    }

    /** The calendar-notes footer. */
    private static final class Notes {
        final List<ProgramNote> notes;
        Notes(List<ProgramNote> notes) { this.notes = notes; }
    }

    private static final Object UNUSED_FOOTER = new Object();

    private final Listener listener;

    private PlannerData data;
    private ProgramProgress progress;
    private String expandedGroupId;
    /** 0 = all years, otherwise 1..4. */
    private int year;
    /** Everything shown, in order: GroupProgress rows, Headers, Notes, UNUSED_FOOTER. */
    private final List<Object> items = new ArrayList<>();
    private int rowCount;
    /** courseCode to the label of the group it was allocated to. */
    private final Map<String, String> allocatedTo = new HashMap<>();
    private Set<String> named;

    public RequirementAdapter(Listener listener) {
        this.listener = listener;
    }

    /** Replaces the displayed state. Every row is rebound: one tick can move courses between groups. */
    public void submit(PlannerData data, ProgramProgress progress, String expandedGroupId, int year) {
        this.data = data;
        this.progress = progress;
        this.expandedGroupId = expandedGroupId;
        this.year = year;
        this.named = data == null ? new java.util.HashSet<String>() : data.namedCourses();
        allocatedTo.clear();
        items.clear();
        rowCount = 0;
        if (progress != null) {
            for (GroupProgress gp : progress.groups) {
                for (String code : gp.satisfiedBy) allocatedTo.put(code, gp.label);
            }
            buildItems();
        }
        notifyDataSetChanged();
    }

    private void buildItems() {
        // Header text is formatted in onBind; only the structure is built here.
        boolean years = data.hasYears();
        if (year == 0) {
            int lastYear = -1;
            for (GroupProgress gp : progress.groups) {
                RequirementGroup g = data.group(gp.groupId);
                if (years && g.year != lastYear) {
                    items.add(new Header(g.year == 0 ? "" : String.valueOf(g.year)));
                    lastYear = g.year;
                }
                addRow(gp);
            }
        } else if (years) {
            // This year's major requirements first (electives last within them) ...
            List<GroupProgress> required = new ArrayList<>(), electives = new ArrayList<>(),
                    anyYear = new ArrayList<>();
            boolean yearHasElective = false;
            for (GroupProgress gp : progress.groups) {
                RequirementGroup g = data.group(gp.groupId);
                if (g.year == year) {
                    if (ProgressCalculator.isElective(g)) {
                        electives.add(gp);
                        yearHasElective = true;
                    } else {
                        required.add(gp);
                    }
                }
            }
            // ... then any-year rules a course of this year can help with.
            for (GroupProgress gp : progress.groups) {
                RequirementGroup g = data.group(gp.groupId);
                if (g.year != 0) continue;
                if (yearHasElective && ProgressCalculator.isElective(g)) continue;
                if (!courses(gp).isEmpty()) anyYear.add(gp);
            }
            if (!required.isEmpty()) {
                items.add(new Header("Y" + year));
                for (GroupProgress gp : required) addRow(gp);
            }
            if (!electives.isEmpty()) {
                items.add(new Header("E" + year));
                for (GroupProgress gp : electives) addRow(gp);
            }
            if (!anyYear.isEmpty()) {
                items.add(new Header("A" + year));
                for (GroupProgress gp : anyYear) addRow(gp);
            }
        } else {
            for (GroupProgress gp : progress.groups) {
                if (!courses(gp).isEmpty()) addRow(gp);
            }
        }

        List<ProgramNote> notes = new ArrayList<>();
        for (ProgramNote n : data.programNotes) {
            if (year == 0 || n.year == 0 || n.year == year) notes.add(n);
        }
        if (!notes.isEmpty()) items.add(new Notes(notes));
        if (year == 0 && progress.requirementsVerified && !progress.unusedCompleted.isEmpty()) {
            items.add(UNUSED_FOOTER);
        }
    }

    private void addRow(GroupProgress gp) {
        items.add(gp);
        rowCount++;
    }

    /** How many requirement rows the current filter shows. */
    public int visibleRowCount() {
        return rowCount;
    }

    public void setExpandedGroupId(String groupId) {
        int before = indexOf(expandedGroupId);
        int after = indexOf(groupId);
        expandedGroupId = groupId;
        if (before >= 0) notifyItemChanged(before);
        if (after >= 0 && after != before) notifyItemChanged(after);
    }

    public String getExpandedGroupId() {
        return expandedGroupId;
    }

    private int indexOf(String groupId) {
        if (groupId == null) return -1;
        for (int i = 0; i < items.size(); i++) {
            Object o = items.get(i);
            if (o instanceof GroupProgress && groupId.equals(((GroupProgress) o).groupId)) return i;
        }
        return -1;
    }

    /**
     * The courses a row lists under the current filter. A row that belongs to the selected
     * year lists all its courses; an any-year row lists only that year's courses.
     */
    private List<String> courses(GroupProgress gp) {
        RequirementGroup g = data.group(gp.groupId);
        List<String> all = data.displayCourses(g);
        if (year == 0 || g.year == year) return all;
        List<String> out = new ArrayList<>();
        for (String code : all) {
            if (RequirementText.yearOf(code) == year) out.add(code);
        }
        return out;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @Override
    public int getItemViewType(int position) {
        Object o = items.get(position);
        if (o instanceof GroupProgress) return TYPE_ROW;
        if (o instanceof Header) return TYPE_HEADER;
        if (o instanceof Notes) return TYPE_NOTES;
        return TYPE_FOOTER;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case TYPE_FOOTER:
                return new FooterHolder(inflater.inflate(R.layout.item_requirement_footer, parent, false));
            case TYPE_HEADER:
                return new TextHolder(inflater.inflate(R.layout.item_requirement_header, parent, false));
            case TYPE_NOTES:
                return new TextHolder(inflater.inflate(R.layout.item_requirement_notes, parent, false));
            default:
                return new RowHolder(inflater.inflate(R.layout.item_requirement_row, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object o = items.get(position);
        Context ctx = holder.itemView.getContext();
        if (holder instanceof FooterHolder) {
            ((FooterHolder) holder).unused.setText(join(progress.unusedCompleted, ", "));
        } else if (o instanceof Header) {
            ((TextHolder) holder).text.setText(headerText(ctx, ((Header) o).text));
        } else if (o instanceof Notes) {
            StringBuilder sb = new StringBuilder();
            for (ProgramNote n : ((Notes) o).notes) {
                if (sb.length() > 0) sb.append("\n\n");
                sb.append("• ");
                if (n.year > 0 && year == 0) sb.append(ctx.getString(R.string.planner_year_n, n.year)).append(": ");
                sb.append(n.text);
            }
            ((TextHolder) holder).text.setText(sb.toString());
        } else {
            bindRow((RowHolder) holder, (GroupProgress) o);
        }
    }

    private String headerText(Context ctx, String key) {
        if (key.isEmpty()) return ctx.getString(R.string.planner_section_any_year);
        char kind = key.charAt(0);
        if (Character.isDigit(kind)) return ctx.getString(R.string.planner_year_n, Integer.parseInt(key));
        int y = Integer.parseInt(key.substring(1));
        if (kind == 'Y') return ctx.getString(R.string.planner_section_year_required, y);
        if (kind == 'E') return ctx.getString(R.string.planner_section_year_electives, y);
        return ctx.getString(R.string.planner_section_year_any, y);
    }

    // ------------------------------------------------------------ rows

    private void bindRow(RowHolder h, final GroupProgress gp) {
        Context ctx = h.itemView.getContext();
        RequirementGroup group = data.group(gp.groupId);
        List<String> eligible = data.eligibleCourses(group);
        List<String> shown = courses(gp);
        boolean elective = ProgressCalculator.isElective(group);
        // A year filter opens every row on that year's courses; otherwise one row at a time.
        boolean expanded = year != 0 || gp.groupId.equals(expandedGroupId);

        h.met.setChecked(gp.isComplete);
        h.label.setText(gp.label);
        h.credits.setText(ctx.getString(R.string.planner_group_credits,
                RequirementText.credits(gp.creditsEarned), RequirementText.credits(gp.creditsNeeded)));
        h.rule.setText(RequirementText.describe(group, eligible));

        if (gp.satisfiedBy.isEmpty()) {
            h.done.setVisibility(View.GONE);
        } else {
            h.done.setVisibility(View.VISIBLE);
            h.done.setText(ctx.getString(R.string.planner_group_done, join(gp.satisfiedBy, ", ")));
        }

        if (gp.isComplete) {
            h.remaining.setVisibility(View.GONE);
        } else {
            h.remaining.setVisibility(View.VISIBLE);
            String options = join(gp.remainingOptions, ", ");
            List<String> pool = elective ? data.displayCourses(group) : eligible;
            int notYetDone = 0;
            for (String code : pool) if (!data.completed.contains(code)) notYetDone++;
            if (notYetDone > gp.remainingOptions.size()) options += "…";
            h.remaining.setText(options.isEmpty()
                    ? ctx.getString(R.string.planner_group_need_only,
                            RequirementText.credits(gp.creditsRemaining()))
                    : ctx.getString(R.string.planner_group_need,
                            RequirementText.credits(gp.creditsRemaining()), options));
        }

        if (year != 0) {
            h.expand.setText(ctx.getString(elective ? R.string.planner_year_electives_count
                    : R.string.planner_year_courses, year, shown.size()));
            h.header.setOnClickListener(null);
            h.header.setClickable(false);
        } else {
            h.expand.setText(ctx.getString(expanded ? R.string.planner_hide_courses
                    : R.string.planner_show_courses, shown.size()));
            h.header.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onRowToggled(gp.groupId);
                }
            });
        }
        h.expand.setVisibility(shown.isEmpty() && year == 0 ? View.GONE : View.VISIBLE);
        h.header.setContentDescription(gp.label + ", "
                + ctx.getString(gp.isComplete ? R.string.planner_a11y_met : R.string.planner_a11y_open)
                + ", " + h.credits.getText());

        h.courses.removeAllViews();
        if (!expanded) {
            h.courses.setVisibility(View.GONE);
            return;
        }
        h.courses.setVisibility(View.VISIBLE);
        for (String code : orderForDisplay(shown, gp)) {
            h.courses.addView(courseCheckBox(ctx, code, gp));
        }
    }

    /**
     * Courses counting here first, then other completed ones, then courses the program names
     * (its major/required courses), then the rest - each part in code order.
     */
    private List<String> orderForDisplay(List<String> shown, GroupProgress gp) {
        List<String> out = new ArrayList<>();
        for (String code : gp.satisfiedBy) {
            boolean electiveHere = ProgressCalculator.isElective(data.group(gp.groupId));
            if (electiveHere || shown.contains(code)) out.add(code);
        }
        for (String code : shown) {
            if (!out.contains(code) && data.completed.contains(code)) out.add(code);
        }
        for (String code : shown) {
            if (!out.contains(code) && named.contains(code)) out.add(code);
        }
        for (String code : shown) {
            if (!out.contains(code)) out.add(code);
        }
        return out;
    }

    private View courseCheckBox(Context ctx, final String code, GroupProgress gp) {
        Course course = data.coursesByCode().get(code);
        String title = course == null || course.title == null ? "" : course.title;
        String credits = RequirementText.credits(course == null ? 0 : course.credits);

        SpannableStringBuilder text = new SpannableStringBuilder(
                ctx.getString(R.string.planner_course_format, code, title, credits));

        String elsewhere = allocatedTo.get(code);
        if (elsewhere != null && !gp.satisfiedBy.contains(code)) {
            appendNote(ctx, text, ctx.getString(R.string.planner_counted_elsewhere, elsewhere), true);
        } else if (data.completed.contains(code) && !gp.satisfiedBy.contains(code)) {
            appendNote(ctx, text, ctx.getString(R.string.planner_not_needed_here), true);
        } else if (named.contains(code) && ProgressCalculator.isElective(data.group(gp.groupId))) {
            appendNote(ctx, text, ctx.getString(R.string.planner_required_by_program), true);
        }

        CourseRequirements req = data.requirementsFor(code);
        if (req == null) {
            appendNote(ctx, text, ctx.getString(R.string.planner_req_none), false);
        } else {
            if (!req.prerequisites.isEmpty()) {
                appendNote(ctx, text, ctx.getString(R.string.planner_req_prereq, req.prerequisites), false);
            }
            if (!req.corequisites.isEmpty()) {
                appendNote(ctx, text, ctx.getString(R.string.planner_req_coreq, req.corequisites), false);
            }
            if (!req.exclusions.isEmpty()) {
                appendNote(ctx, text, ctx.getString(R.string.planner_req_exclusions, req.exclusions), false);
            }
        }

        CheckBox box = new CheckBox(ctx);
        box.setText(text);
        box.setTextSize(13);
        box.setTextColor(ContextCompat.getColor(ctx, R.color.on_surface));
        box.setButtonTintList(ContextCompat.getColorStateList(ctx, R.color.laurier_purple));
        box.setMinHeight((int) (44 * ctx.getResources().getDisplayMetrics().density));
        int pad = (int) (4 * ctx.getResources().getDisplayMetrics().density);
        box.setPadding(box.getPaddingLeft(), pad, box.getPaddingRight(), pad);
        // No id and no saved state: the database is the source of truth, and duplicate ids
        // across rows would cross-wire the framework's view-state restore on rotation.
        box.setSaveEnabled(false);
        box.setChecked(data.completed.contains(code));
        box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                listener.onCourseToggled(code, checked);
            }
        });
        box.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /** Adds a smaller second line; accent colour for allocation notes, grey for calendar text. */
    private static void appendNote(Context ctx, SpannableStringBuilder sb, String line, boolean accent) {
        sb.append('\n');
        int start = sb.length();
        sb.append(line);
        int color = ContextCompat.getColor(ctx, accent ? R.color.laurier_purple : R.color.on_surface_variant);
        sb.setSpan(new ForegroundColorSpan(color), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(0.9f), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static String join(List<String> values, String sep) {
        StringBuilder sb = new StringBuilder();
        for (String v : values) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(v);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------ holders

    static final class RowHolder extends RecyclerView.ViewHolder {
        final View header;
        final CheckBox met;
        final TextView label, credits, rule, done, remaining, expand;
        final LinearLayout courses;

        RowHolder(View v) {
            super(v);
            header    = v.findViewById(R.id.ll_requirement_header);
            met       = v.findViewById(R.id.cb_requirement_met);
            label     = v.findViewById(R.id.tv_requirement_label);
            credits   = v.findViewById(R.id.tv_requirement_credits);
            rule      = v.findViewById(R.id.tv_requirement_rule);
            done      = v.findViewById(R.id.tv_requirement_done);
            remaining = v.findViewById(R.id.tv_requirement_remaining);
            expand    = v.findViewById(R.id.tv_requirement_expand);
            courses   = v.findViewById(R.id.ll_requirement_courses);
            met.setSaveEnabled(false);
        }
    }

    static final class TextHolder extends RecyclerView.ViewHolder {
        final TextView text;

        TextHolder(View v) {
            super(v);
            text = v.findViewById(R.id.tv_item_text_block);
        }
    }

    static final class FooterHolder extends RecyclerView.ViewHolder {
        final TextView unused;

        FooterHolder(View v) {
            super(v);
            unused = v.findViewById(R.id.tv_unused_courses);
        }
    }
}
