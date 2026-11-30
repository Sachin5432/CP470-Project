# Laurier Pathways

Android (Java) app that helps Wilfrid Laurier undergraduates discover minors, options and
concentrations through a 56-item interest quiz, and lets department admins see program
interest analytics.

## How quiz matching works

1. Each of the 56 activity items is answered 0–4 (Strongly dislike → Strongly like). There
   are 8 items per interest tag, so each tag totals 0–32.
2. A program lists its tags (e.g. `TECH,DATA`). Its match is the student's average interest
   across those tags: `round(100 * sum(interest in tags) / (tagCount * 32))`.
3. Programs sort by match descending; ties break on interest in the program's first tag,
   then `programId` alphabetically.

Courses are scored with the same formula, using tags derived from the subject prefix
(`CourseTagMap`).

## Known limitations (intentional)

- **Programs with the same tag set score identically.** Every ARTS-only minor ties for an
  arts-leaning student, separated only by the alphabetical tie-break. The quiz identifies the
  *field* a student fits, not the single best program within it.
- **Required-course flags are representative, not official.** Course codes, titles and credit
  weights are real (2026/27 calendar), but `isRequired = 1` marks the six lowest-numbered
  courses of each subject. Each program's authoritative requirement list lives on a
  per-program calendar page that was not scraped.
