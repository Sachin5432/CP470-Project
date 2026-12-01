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
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.EnrollmentStats;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shows the Degree Path Planner checklist in a RecyclerView.
 *
 * The list can hold four kinds of item:
 *   a requirement row (one requirement group),
 *   a heading (for example "Year 2"),
 *   the calendar notes for the program,
 *   a footer listing completed courses that do not count toward this program.
 *
 * Tapping a requirement row opens it to show one checkbox per course.
 * Ticking a checkbox tells the PlannerActivity, which saves it and refreshes the list.
 *
 * Honours majors are laid out by year. With "All years" chosen, the rows are grouped
 * under Year 1 to Year 4 headings. With one year chosen, the list shows that year's
 * requirements, then its electives, then any year requirements that a course from
 * that year could help with.
 */
public class RequirementAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /** The PlannerActivity implements this to hear about taps. */
    public interface Listener {
        void onCourseToggled(String courseCode, boolean completed);
        void onRowToggled(String groupId);
    }

    // The four kinds of item in the list.
    private static final int TYPE_ROW = 0;
    private static final int TYPE_FOOTER = 1;
    private static final int TYPE_HEADER = 2;
    private static final int TYPE_NOTES = 3;

    /** A heading in the list. */
    private static class Heading {
        final String text;

        Heading(String text) {
            this.text = text;
        }
    }

    /** The calendar notes shown near the bottom of the list. */
    private static class NotesItem {
        final List<ProgramNote> notes;

        NotesItem(List<ProgramNote> notes) {
            this.notes = notes;
        }
    }

    /** Marks the place of the "not counted toward this program" footer. */
    private static final Object FOOTER = new Object();

    private final Context context;
    private final Listener listener;

    private PlannerData data;
    private ProgramProgress progress;
    private String expandedGroupId;

    /** 0 means "All years", otherwise the chosen year (1 to 4). */
    private int year;

    /** Everything shown in the list, in order. Each entry is a GroupProgress, Heading, NotesItem or FOOTER. */
    private final List<Object> items = new ArrayList<>();

    /** How many requirement rows are showing. */
    private int rowCount;

    /** For each completed course, the label of the group it counted toward. */
    private final Map<String, String> countedToward = new HashMap<>();

    /** Every course the program names in one of its groups. */
    private Set<String> namedCourses = new HashSet<>();

    public RequirementAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    /** Shows new data. Every row is redrawn because one tick can move courses between groups. */
    public void submit(PlannerData data, ProgramProgress progress, String expandedGroupId, int year) {
        this.data = data;
        this.progress = progress;
        this.expandedGroupId = expandedGroupId;
        this.year = year;

        namedCourses = new HashSet<>();
        if (data != null) {
            namedCourses = data.namedCourses();
        }

        countedToward.clear();
        items.clear();
        rowCount = 0;

        if (progress != null) {
            for (GroupProgress group : progress.groups) {
                for (String code : group.satisfiedBy) {
                    countedToward.put(code, group.label);
                }
            }
            buildItems();
        }
        notifyDataSetChanged();
    }

    /** How many requirement rows are showing with the current year filter. */
    public int visibleRowCount() {
        return rowCount;
    }

    public String getExpandedGroupId() {
        return expandedGroupId;
    }

    /** Opens one row (and closes the one that was open). */
    public void setExpandedGroupId(String groupId) {
        int oldPosition = positionOf(expandedGroupId);
        int newPosition = positionOf(groupId);
        expandedGroupId = groupId;

        if (oldPosition >= 0) {
            notifyItemChanged(oldPosition);
        }
        if (newPosition >= 0 && newPosition != oldPosition) {
            notifyItemChanged(newPosition);
        }
    }

    /** The list position of a group's row, or -1. */
    private int positionOf(String groupId) {
        if (groupId == null) {
            return -1;
        }
        for (int i = 0; i < items.size(); i++) {
            Object item = items.get(i);
            if (item instanceof GroupProgress) {
                GroupProgress group = (GroupProgress) item;
                if (groupId.equals(group.groupId)) {
                    return i;
                }
            }
        }
        return -1;
    }

    // Building the list

    private void buildItems() {
        if (year == 0) {
            buildAllYearsList();
        } else if (data.hasYears()) {
            buildOneYearList();
        } else {
            // A minor has no years. Show the rows that have a course from the chosen year.
            for (GroupProgress group : progress.groups) {
                if (!coursesToShow(group).isEmpty()) {
                    addRow(group);
                }
            }
        }

        // The calendar notes for this year (or all of them for "All years").
        List<ProgramNote> notes = new ArrayList<>();
        for (ProgramNote note : data.programNotes) {
            if (year == 0 || note.year == 0 || note.year == year) {
                notes.add(note);
            }
        }
        if (!notes.isEmpty()) {
            items.add(new NotesItem(notes));
        }

        // The "not counted toward this program" footer, only in the "All years" view.
        boolean hasUnused = !progress.unusedCompleted.isEmpty();
        if (year == 0 && progress.requirementsVerified && hasUnused) {
            items.add(FOOTER);
        }
    }

    /** Every row in order. For a major, a heading is added each time the year changes. */
    private void buildAllYearsList() {
        boolean hasYears = data.hasYears();
        int lastYear = -1;

        for (GroupProgress group : progress.groups) {
            RequirementGroup rule = data.group(group.groupId);
            if (hasYears && rule.year != lastYear) {
                if (rule.year == 0) {
                    items.add(new Heading(context.getString(R.string.planner_section_any_year)));
                } else {
                    items.add(new Heading(context.getString(R.string.planner_year_n, rule.year)));
                }
                lastYear = rule.year;
            }
            addRow(group);
        }
    }

    /**
     * For a major with one year chosen, three sections:
     *   1. that year's required courses
     *   2. that year's electives
     *   3. any year requirements that a course from this year could help with
     */
    private void buildOneYearList() {
        List<GroupProgress> required = new ArrayList<>();
        List<GroupProgress> electives = new ArrayList<>();
        List<GroupProgress> anyYear = new ArrayList<>();

        for (GroupProgress group : progress.groups) {
            RequirementGroup rule = data.group(group.groupId);
            if (rule.year != year) {
                continue;
            }
            if (ProgressCalculator.isElective(rule)) {
                electives.add(group);
            } else {
                required.add(group);
            }
        }

        boolean yearHasElectives = !electives.isEmpty();
        for (GroupProgress group : progress.groups) {
            RequirementGroup rule = data.group(group.groupId);
            if (rule.year != 0) {
                continue;
            }
            // If this year already has its own electives, skip the general electives.
            if (yearHasElectives && ProgressCalculator.isElective(rule)) {
                continue;
            }
            if (!coursesToShow(group).isEmpty()) {
                anyYear.add(group);
            }
        }

        if (!required.isEmpty()) {
            items.add(new Heading(context.getString(R.string.planner_section_year_required, year)));
            for (GroupProgress group : required) {
                addRow(group);
            }
        }
        if (!electives.isEmpty()) {
            items.add(new Heading(context.getString(R.string.planner_section_year_electives, year)));
            for (GroupProgress group : electives) {
                addRow(group);
            }
        }
        if (!anyYear.isEmpty()) {
            items.add(new Heading(context.getString(R.string.planner_section_year_any, year)));
            for (GroupProgress group : anyYear) {
                addRow(group);
            }
        }
    }

    private void addRow(GroupProgress group) {
        items.add(group);
        rowCount++;
    }

    /**
     * The courses a row lists. With a year chosen, a row from a different year
     * (an "any year" row) only lists courses from the chosen year.
     */
    private List<String> coursesToShow(GroupProgress group) {
        RequirementGroup rule = data.group(group.groupId);
        List<String> allCourses = data.displayCourses(rule);

        if (year == 0 || rule.year == year) {
            return allCourses;
        }
        List<String> thisYearOnly = new ArrayList<>();
        for (String code : allCourses) {
            if (RequirementText.yearOf(code) == year) {
                thisYearOnly.add(code);
            }
        }
        return thisYearOnly;
    }

    // RecyclerView methods

    @Override
    public int getItemCount() {
        return items.size();
    }

    @Override
    public int getItemViewType(int position) {
        Object item = items.get(position);
        if (item instanceof GroupProgress) {
            return TYPE_ROW;
        }
        if (item instanceof Heading) {
            return TYPE_HEADER;
        }
        if (item instanceof NotesItem) {
            return TYPE_NOTES;
        }
        return TYPE_FOOTER;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_FOOTER) {
            View view = inflater.inflate(R.layout.item_requirement_footer, parent, false);
            return new FooterHolder(view);
        }
        if (viewType == TYPE_HEADER) {
            View view = inflater.inflate(R.layout.item_requirement_header, parent, false);
            return new TextHolder(view);
        }
        if (viewType == TYPE_NOTES) {
            View view = inflater.inflate(R.layout.item_requirement_notes, parent, false);
            return new TextHolder(view);
        }
        View view = inflater.inflate(R.layout.item_requirement_row, parent, false);
        return new RowHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object item = items.get(position);

        if (item instanceof GroupProgress) {
            showRow((RowHolder) holder, (GroupProgress) item);
        } else if (item instanceof Heading) {
            ((TextHolder) holder).text.setText(((Heading) item).text);
        } else if (item instanceof NotesItem) {
            ((TextHolder) holder).text.setText(notesText((NotesItem) item));
        } else {
            ((FooterHolder) holder).unused.setText(joinWithCommas(progress.unusedCompleted));
        }
    }

    /** The notes as bullet points, for example "• Year 2: A minimum GPA of 5.0". */
    private String notesText(NotesItem item) {
        String text = "";
        for (ProgramNote note : item.notes) {
            if (!text.isEmpty()) {
                text = text + "\n\n";
            }
            text = text + "• ";
            if (note.year > 0 && year == 0) {
                text = text + context.getString(R.string.planner_year_n, note.year) + ": ";
            }
            text = text + note.text;
        }
        return text;
    }

    // A requirement row

    private void showRow(RowHolder row, final GroupProgress group) {
        RequirementGroup rule = data.group(group.groupId);
        List<String> eligible = data.eligibleCourses(rule);
        List<String> shownCourses = coursesToShow(group);
        boolean isElective = ProgressCalculator.isElective(rule);

        // With a year chosen, every row is open. Otherwise only the tapped row is open.
        boolean isOpen = year != 0 || group.groupId.equals(expandedGroupId);

        String earned = RequirementText.credits(group.creditsEarned);
        String needed = RequirementText.credits(group.creditsNeeded);

        row.metBox.setChecked(group.isComplete);
        row.label.setText(group.label);
        row.credits.setText(context.getString(R.string.planner_group_credits, earned, needed));
        String ruleText = RequirementText.describe(rule, eligible);
        String registrations = registrationsText(shownCourses);
        if (registrations != null) {
            ruleText = ruleText + "\n" + registrations;
        }
        row.rule.setText(ruleText);

        // "Done: CP104, CP164"
        if (group.satisfiedBy.isEmpty()) {
            row.done.setVisibility(View.GONE);
        } else {
            row.done.setVisibility(View.VISIBLE);
            row.done.setText(context.getString(R.string.planner_group_done,
                    joinWithCommas(group.satisfiedBy)));
        }

        // "Still need 0.5 credits: CP213, CP216..."
        if (group.isComplete) {
            row.remaining.setVisibility(View.GONE);
        } else {
            row.remaining.setVisibility(View.VISIBLE);
            row.remaining.setText(remainingText(group, rule, eligible, isElective));
        }

        showOpenButton(row, group, shownCourses, isElective, isOpen);

        // What a screen reader says for the row.
        int statusText = R.string.planner_a11y_open;
        if (group.isComplete) {
            statusText = R.string.planner_a11y_met;
        }
        row.header.setContentDescription(group.label + ", "
                + context.getString(statusText) + ", " + row.credits.getText());

        // The course checkboxes, only when the row is open.
        row.courseList.removeAllViews();
        if (!isOpen) {
            row.courseList.setVisibility(View.GONE);
            return;
        }
        row.courseList.setVisibility(View.VISIBLE);
        for (String code : sortForDisplay(shownCourses, group)) {
            row.courseList.addView(makeCourseCheckBox(code, group));
        }
    }

    /**
     * How busy the row's subjects are this term, for example
     * "This term: CP 5,048 registrations". Up to 3 subjects. Null if there are no numbers.
     */
    private String registrationsText(List<String> courses) {
        List<String> subjects = new ArrayList<>();
        for (String code : courses) {
            String subject = ProgressCalculator.subjectOf(code);
            if (!subjects.contains(subject) && data.subjectRegistrations.containsKey(subject)) {
                subjects.add(subject);
            }
            if (subjects.size() == 3) {
                break;
            }
        }
        if (subjects.isEmpty()) {
            return null;
        }

        String text = "";
        for (String subject : subjects) {
            if (!text.isEmpty()) {
                text = text + ", ";
            }
            int count = data.subjectRegistrations.get(subject);
            text = text + subject + " " + EnrollmentStats.withCommas(count) + " registrations";
        }
        return context.getString(R.string.planner_subject_registrations, text);
    }

    /** The "Still need ..." line for an unfinished row. */
    private String remainingText(GroupProgress group, RequirementGroup rule,
                                 List<String> eligible, boolean isElective) {
        String creditsLeft = RequirementText.credits(group.creditsRemaining());
        String options = joinWithCommas(group.remainingOptions);

        // Add "…" if there are more possible courses than the ones listed.
        List<String> allOptions = eligible;
        if (isElective) {
            allOptions = data.displayCourses(rule);
        }
        int notDoneCount = 0;
        for (String code : allOptions) {
            if (!data.completed.contains(code)) {
                notDoneCount++;
            }
        }
        if (notDoneCount > group.remainingOptions.size()) {
            options = options + "…";
        }

        if (options.isEmpty()) {
            return context.getString(R.string.planner_group_need_only, creditsLeft);
        }
        return context.getString(R.string.planner_group_need, creditsLeft, options);
    }

    /** Sets the "Show 5 courses" / "Hide courses" text and what tapping the row does. */
    private void showOpenButton(RowHolder row, final GroupProgress group,
                                List<String> shownCourses, boolean isElective, boolean isOpen) {
        int count = shownCourses.size();

        if (year != 0) {
            // With a year chosen, rows are always open, so tapping does nothing.
            if (isElective) {
                row.openButton.setText(context.getString(R.string.planner_year_electives_count, year, count));
            } else {
                row.openButton.setText(context.getString(R.string.planner_year_courses, year, count));
            }
            row.header.setOnClickListener(null);
            row.header.setClickable(false);
        } else {
            if (isOpen) {
                row.openButton.setText(context.getString(R.string.planner_hide_courses, count));
            } else {
                row.openButton.setText(context.getString(R.string.planner_show_courses, count));
            }
            row.header.setOnClickListener(v -> listener.onRowToggled(group.groupId));
        }

        if (count == 0 && year == 0) {
            row.openButton.setVisibility(View.GONE);
        } else {
            row.openButton.setVisibility(View.VISIBLE);
        }
    }

    /**
     * Puts a row's courses in a helpful order:
     *   1. courses counting toward this row
     *   2. other completed courses
     *   3. courses the program names
     *   4. everything else
     */
    private List<String> sortForDisplay(List<String> shownCourses, GroupProgress group) {
        boolean isElective = ProgressCalculator.isElective(data.group(group.groupId));
        List<String> sorted = new ArrayList<>();

        for (String code : group.satisfiedBy) {
            if (isElective || shownCourses.contains(code)) {
                sorted.add(code);
            }
        }
        for (String code : shownCourses) {
            if (!sorted.contains(code) && data.completed.contains(code)) {
                sorted.add(code);
            }
        }
        for (String code : shownCourses) {
            if (!sorted.contains(code) && namedCourses.contains(code)) {
                sorted.add(code);
            }
        }
        for (String code : shownCourses) {
            if (!sorted.contains(code)) {
                sorted.add(code);
            }
        }
        return sorted;
    }

    // A course checkbox

    /** One course checkbox, with notes and prerequisites in smaller text underneath. */
    private CheckBox makeCourseCheckBox(final String code, GroupProgress group) {
        Course course = data.coursesByCode().get(code);
        String title = "";
        double creditValue = 0;
        if (course != null) {
            creditValue = course.credits;
            if (course.title != null) {
                title = course.title;
            }
        }
        String credits = RequirementText.credits(creditValue);

        SpannableStringBuilder text = new SpannableStringBuilder(
                context.getString(R.string.planner_course_format, code, title, credits));

        // A purple note explaining how this course is being used.
        boolean countsHere = group.satisfiedBy.contains(code);
        String countedFor = countedToward.get(code);
        boolean isElectiveRow = ProgressCalculator.isElective(data.group(group.groupId));

        if (countedFor != null && !countsHere) {
            addNoteLine(text, context.getString(R.string.planner_counted_elsewhere, countedFor), true);
        } else if (data.completed.contains(code) && !countsHere) {
            addNoteLine(text, context.getString(R.string.planner_not_needed_here), true);
        } else if (namedCourses.contains(code) && isElectiveRow) {
            addNoteLine(text, context.getString(R.string.planner_required_by_program), true);
        }

        // Grey lines with the prerequisites, corequisites and exclusions.
        CourseRequirements requirements = data.requirementsFor(code);
        if (requirements == null) {
            addNoteLine(text, context.getString(R.string.planner_req_none), false);
        } else {
            if (!requirements.prerequisites.isEmpty()) {
                addNoteLine(text, context.getString(R.string.planner_req_prereq,
                        requirements.prerequisites), false);
            }
            if (!requirements.corequisites.isEmpty()) {
                addNoteLine(text, context.getString(R.string.planner_req_coreq,
                        requirements.corequisites), false);
            }
            if (!requirements.exclusions.isEmpty()) {
                addNoteLine(text, context.getString(R.string.planner_req_exclusions,
                        requirements.exclusions), false);
            }
        }

        float density = context.getResources().getDisplayMetrics().density;
        int padding = (int) (4 * density);

        CheckBox box = new CheckBox(context);
        box.setText(text);
        box.setTextSize(13);
        box.setTextColor(ContextCompat.getColor(context, R.color.on_surface));
        box.setButtonTintList(ContextCompat.getColorStateList(context, R.color.laurier_purple));
        box.setMinHeight((int) (44 * density));
        box.setPadding(box.getPaddingLeft(), padding, box.getPaddingRight(), padding);
        box.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // The database remembers the ticks, so Android does not need to save the checkbox
        // itself. (If it did, rows with the same ids could get each other's ticks on rotation.)
        box.setSaveEnabled(false);

        box.setChecked(data.completed.contains(code));
        box.setOnCheckedChangeListener((button, isChecked) -> listener.onCourseToggled(code, isChecked));
        return box;
    }

    /** Adds a second, smaller line of text. Purple for notes, grey for calendar text. */
    private void addNoteLine(SpannableStringBuilder text, String line, boolean purple) {
        text.append('\n');
        int start = text.length();
        text.append(line);
        int end = text.length();

        int colorId = R.color.on_surface_variant;
        if (purple) {
            colorId = R.color.laurier_purple;
        }
        int color = ContextCompat.getColor(context, colorId);

        text.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new RelativeSizeSpan(0.9f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static String joinWithCommas(List<String> words) {
        String text = "";
        for (String word : words) {
            if (!text.isEmpty()) {
                text = text + ", ";
            }
            text = text + word;
        }
        return text;
    }

    // View holders

    /** The views in one requirement row. */
    static class RowHolder extends RecyclerView.ViewHolder {
        final View header;
        final CheckBox metBox;
        final TextView label;
        final TextView credits;
        final TextView rule;
        final TextView done;
        final TextView remaining;
        final TextView openButton;
        final LinearLayout courseList;

        RowHolder(View view) {
            super(view);
            header = view.findViewById(R.id.ll_requirement_header);
            metBox = view.findViewById(R.id.cb_requirement_met);
            label = view.findViewById(R.id.tv_requirement_label);
            credits = view.findViewById(R.id.tv_requirement_credits);
            rule = view.findViewById(R.id.tv_requirement_rule);
            done = view.findViewById(R.id.tv_requirement_done);
            remaining = view.findViewById(R.id.tv_requirement_remaining);
            openButton = view.findViewById(R.id.tv_requirement_expand);
            courseList = view.findViewById(R.id.ll_requirement_courses);
            metBox.setSaveEnabled(false);
        }
    }

    /** A view holder with just one TextView (headings and notes). */
    static class TextHolder extends RecyclerView.ViewHolder {
        final TextView text;

        TextHolder(View view) {
            super(view);
            text = view.findViewById(R.id.tv_item_text_block);
        }
    }

    /** The "not counted toward this program" footer. */
    static class FooterHolder extends RecyclerView.ViewHolder {
        final TextView unused;

        FooterHolder(View view) {
            super(view);
            unused = view.findViewById(R.id.tv_unused_courses);
        }
    }
}
