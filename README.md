# Laurier Pathways

Android (Java) app that helps Wilfrid Laurier undergraduates discover minors, options and
concentrations through a 25-question quiz, plan their courses with a per-program checklist,
and lets department admins see program interest analytics.

## The quiz (25 questions, 4 pages)

- **Subject strengths (11):** Mathematics, English, Chemistry, History, Computer Science,
  Visual Arts or Design, Physics, Philosophy, Biology, Business or Economics, Health and
  Physical Education. Rated *Struggled → One of my best*, or *I didn't take this subject*.
- **Activity interests (14):** two work-activity statements per interest tag, rated
  *Strongly dislike → Strongly like*.

Every item feeds one of seven tags (TECH, DESIGN, DATA, BUSINESS, SCIENCE, ARTS, HEALTH).
Mathematics feeds DATA, Computer Science feeds TECH, Physics and Chemistry feed SCIENCE,
English, History and Philosophy feed ARTS, and Biology and Health and PE feed HEALTH.

## How matching works

1. **Score each tag 0–100:** the points it earned (each answer 0–4) as a percentage of the
   points it could have earned. A subject marked *didn't take it* is left out entirely, so
   it neither helps nor hurts.
2. **Score each program:** the average of the tag scores for the tags it lists
   (e.g. `TECH,DATA`).
3. **Sort:** match descending; ties break on the program's first tag score, then
   `programId` alphabetically.

Courses are scored the same way, with tags derived from the subject prefix
(`CourseTagMap`). All rounding is integer half-up.

## Degree Path Planner (course checklist)

**Getting there.** The **Planner** tab in the bottom bar lists 125 programs: 80 honours
majors plus 45 minors, options and concentrations. It has search, a type filter and your
progress in each. You don't need to take the quiz first. A program's detail screen also has a
**View checklist** button.

**Honours majors.** Majors come from the calendar's program pages (2026/27), so "Honours BSc
Computer Science" sits alongside the Computer Science Minor. The calendar lays majors out year
by year, so the checklist does too, under Year 1–4 headings. Each major's leftover credits up
to its 20.0 total become **Electives**, a requirement that any course can fill.

**By year, for a major.** Picking *Year 2* shows that year's major courses first. Next come
that year's electives, listing related courses in the major's own subjects (CP and MA for
Computer Science) that the major does not require. Last are any-year requirements that a
Year 2 course can help with. The 3-year General BA/BSc routes, co-op, combined-honours,
LLB-stream and double-degree variants are not included; they are routes through the same
majors.

**The checklist.** Each row is one requirement scraped from the 2026/27 calendar: what it
needs, what you have done toward it, and what is left. The header shows credits earned
against the program total, and it scrolls away while you read the list. Tap a row to see its
courses and tick them off. A row's own checkbox is read-only, because a requirement is met by
courses, not ticked directly.

**By year.** The *All years / Year 1–4* chips switch to a year view. It shows every
requirement a course from that year can help with, opened to just that year's courses. Year
comes from the course number (CP104 → Year 1, ST362 → Year 3; 400-level and above → Year 4).

**Course requirements.** Under every course the checklist shows the calendar's
prerequisites, co-requisites and exclusions, word for word, from
`course_requirements.csv` (scraped from the 2026/27 calendar's course pages). The text is
shown, not evaluated: the rules are free text ("one of (MA101 or MA103); and …",
registration requirements, minimum grades), and the planner still has no prerequisite graph.

**Data.** For minors, options and concentrations, `requirement_groups.csv` holds 161 rules
across 45 programs, with 452 explicit course links in `requirement_group_courses.csv`. The
honours majors add their own rules to the same files. Every rule is one of five types, and
none of them needs a prerequisite graph:

| Rule | Meaning | Example |
|---|---|---|
| `REQUIRED` | one named course | CP104 |
| `ONE_OF` | any one course from a list | MA101 or MA103 |
| `CREDITS_FROM_LIST` | N credits from an explicit list | 0.5 from the brain-and-behaviour PS courses |
| `CREDITS_FROM_SUBJECT` | N credits in a subject, optional level window | 1.5 senior CP credits |
| `ELECTIVE` | N credits from any course (majors only) | 2.5 Year 2 electives |

Subject and level come from the course code (`CP213` → `CP`, 200-level), so `Course` has no
new columns.

**Matching (`ProgressCalculator`).** Each completed course counts toward **at most one**
requirement. Requirements are filled most-constrained first: `REQUIRED`, then `ONE_OF`, then
explicit lists (smallest first), then subject rules (highest level floor first). Without this
rule, PS260 would count as both a senior Psychology credit and a breadth credit, and the bar
would reach 100% before the minor was done. A student with the credits but not the required
distribution sees the true lower number. The surplus is listed under *not counted toward
this program*.

**Database.** Room version 3. `MIGRATION_1_2` adds the two requirement tables, and
`MIGRATION_2_3` adds each requirement's `year`. On an upgraded install the repository notices
the empty requirement tables on first use and loads them without touching the student's
progress or bookmarks.

**Calendar notes.** Every program, minor or major, also shows the calendar's own rules the
checklist can't track (GPA minimums, caps, residency, campus, eligibility) under **From the
calendar**, from `program_notes.csv`.

## Known limitations (intentional)

- **Programs with the same tag set score identically.** Every ARTS-only minor ties for an
  arts-leaning student, separated only by the alphabetical tie-break. The quiz identifies the
  *field* a student fits, not the single best program within it.
- **The checklist is unofficial.** Some calendar rules were simplified (e.g. Social
  Entrepreneurship's ~100-course elective pool is 10 representative courses). Every
  simplification under-counts, never over-counts. Minimum grades and GPAs, caps (e.g.
  History's "at most 1.0 at 100-level"), residency rules, eligibility exclusions and
  approval-based substitutions are not checked. They are shown as calendar notes instead.
- **Major requirements are parsed from free text, so coverage varies.** Lines with a
  clear shape become checklist rules. These include required courses, "X (or Y)", "three of
  …", "N credits from: list", "N senior CP credits at the 300 level" and "N elective credits".
  Every other line (GPA and progression rules, caps, unusual wording) is shown word for word
  under **From the calendar**, never dropped. Science and math majors parse almost fully. Some
  Arts and professional programs (BBA, Music, Multidisciplinary Studies) are mostly free text,
  so their checklist is mainly electives plus those notes. A credit counted under Electives
  may really belong to a rule that is only a note, so treat these checklists as a guide.
- **Four calendar course codes have no 2026/27 course page** (CP114, the old alternative to
  CP164, plus MB300, HI101 and HI384). Requirements that name them ignore them and never
  credit them.
- **`program_courses.csv` (`isRequired`) is a placeholder**, not the official requirement list:
  it marks the six lowest-numbered courses of each subject. The planner doesn't use it. It
  reads the requirement tables above.
- **Minors, options and concentrations only.** The 2026/27 calendar lists 327 credentials
  (195 degrees and majors, 132 minors, options, concentrations, specializations and
  certificates). Year-by-year degree requirements don't fit this model, so the app seeds 48
  of the minors, options and concentrations.
