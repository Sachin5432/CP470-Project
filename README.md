# Laurier Pathways

An Android app (Java) for Wilfrid Laurier students. It helps them:

- **find** majors, minors and options that fit their interests (the quiz)
- **track** their progress in any program (the Degree Path Planner)
- **see** how many students are in each faculty and program (the home page)
- **see** what students are interested in (the admin dashboard)

Program and course data comes from the Laurier 2026/27 Academic Calendar.
Enrollment numbers come from Laurier's Registrar's Report (Fall 2026).

## How to run

1. Open the project in Android Studio.
2. Start an emulator (Android 10 or newer).
3. Press **Run**.

On the first screen:

- tap **Continue as Student** to use the quiz and planner
- or enter PIN **1911** to open the admin dashboard

## The quiz

- First question: **are you already a Laurier student?** If yes, pick your program from a list.
- **35 questions** on 5 pages.
- **14 subject questions:** "How strong were you in Chemistry?"
- **21 activity questions:** "How much would you like to write a program?"
- Every question belongs to one of **7 interests**: Tech, Design, Data, Business, Science, Arts, Health.

**How matching works**

1. Each interest gets a score from 0 to 100%.
2. Each program has interest tags, for example the Computer Science Minor is Tech and Data.
3. A program's match is the average of the student's scores for its tags.
4. What the student sees:
   - **Future student:** the top 3 majors and the top 3 minors or options.
   - **Current student:** the top 3 minors or options (not the one in their own subject), plus the minors other students in their major actually take.
5. If two programs tie, the one with more students comes first.

Example: Tech 90% and Data 70% gives the Computer Science Minor an 80% match.

**Demo fill:** the button at the top of the quiz fills in all the answers for a chosen interest, so the quiz can be shown quickly.

Every finished quiz is saved, so the admin dashboard can show quiz results even after the app restarts.

## The home page

- Total students at Laurier, undergraduate and graduate.
- Students in each faculty, as bars.
- The most popular majors and the most popular minors.

## The Degree Path Planner

- Open the **Planner** tab and pick any program (80 majors, 40 minors, 5 options).
- Each program is a checklist of requirements, for example "CP104 is required" or "1.5 credits of CP at 200 level or above".
- Tick the courses you have finished. The progress bar updates straight away.
- Each course counts toward only one requirement, so progress is never overcounted.
- Majors can be viewed year by year.
- Each program shows how many students are in it, and each requirement shows how many course registrations its subject has this term.

## The admin dashboard

- Most viewed, most recommended and most bookmarked programs.
- Quiz insights: number of quizzes taken, most common interest, and the average score for each interest.
- **Reset Demo Data** puts everything back to the starting demo state.

## Where things are

| Folder | What is in it |
|---|---|
| `app/src/main/assets/` | The calendar data as CSV files |
| `controller/` | The logic: quiz scoring and planner progress |
| `data/` | The database and the code that reads and saves data |
| `ui/` | The screens |
| `app/src/test/` | Unit tests |
| `tools/build_enrollment_data.py` | Rebuilds the enrollment CSV files from the Registrar's Report |

## Updating the enrollment numbers

When a new Registrar's Report comes out, run this from the project folder, then rebuild the app:

```
python tools/build_enrollment_data.py 2027
```

## Tests

Run all the unit tests with:

```
./gradlew test
```

## Limitations

- Programs with the same interest tags get the same quiz score.
- The planner does not check prerequisites, grades or GPA rules. It shows them as notes.
- Concentrations are not included yet.
- Data is saved on the phone only, not online.
