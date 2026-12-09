# Laurier Pathways — Project Charter & Engineering Guide

> **Course / Term:** CP470 — Mobile System Design & Engineering · Fall 2026  
> **Institution:** Wilfrid Laurier University  
> **Package / Namespace:** `com.example.laurierpathway`

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [Problem Statement & Project Objectives](#2-problem-statement--project-objectives)
3. [Scope Statement & Evolution from Blueprint](#3-scope-statement--evolution-from-blueprint)
4. [System Architecture & Technical Specifications](#4-system-architecture--technical-specifications)
5. [Data Model & Internal Contracts](#5-data-model--internal-contracts)
6. [Team Roles, Governance & Collaboration Protocol](#6-team-roles-governance--collaboration-protocol)
7. [Milestones, Backlog & Current Delivery Status](#7-milestones-backlog--current-delivery-status)
8. [Quality Assurance & Risk Register](#8-quality-assurance--risk-register)
9. [Getting Started, Usage & Maintenance](#9-getting-started-usage--maintenance)

---

## 1. Executive Summary

**Laurier Pathways** is an offline-first native Java Android application built for **Wilfrid Laurier University** students and academic administrators. It helps prospective and current students discover majors, minors, and options aligned with their interests and career goals, track credit completion across overlapping degree requirements, and explore real Laurier enrollment trends—while providing academic departments with a role-guarded analytics dashboard tracking live student interest.

| Charter Attribute | Specification |
|---|---|
| **Project Title** | Laurier Pathways (Android MVP) |
| **Platform & Language** | Android (Java 11, XML Views) · `minSdk 29` (Android 10) · `targetSdk 36` |
| **Architecture Pattern** | Textbook 3-Tier MVC (View / Controller / Async Repository) + Multi-Activity Navigation |
| **Persistence Layer** | Offline-First Room SQLite (`v5`, 13 entities, 4 migrations) + CSV Asset Seeder |
| **Authoritative Data** | Laurier 2026/27 Academic Calendar (125 programs, 2,365 courses) & Fall 2026 Registrar's Report |
| **Team Structure** | 5-Developer Parallel Workflow (Teammates A–E) |
| **Target Milestones** | M1 Foundation (Nov 22) · M2 Core E2E (Nov 27) · M3 QA & Freeze (Dec 5) · Demo (Dec 7) |
| **Current Project State** | Core MVP & Blueprint Extensions Implemented · 17 Unit Test Suites (183 tests) + 2 Instrumented Suites |

---

## 2. Problem Statement & Project Objectives

### Problem Statement
Navigating university academic calendars is fragmented and error-prone. Laurier students often struggle to identify minors or options that complement their major, determine how already-completed courses satisfy overlapping requirements across multiple programs, or connect academic credentials to career paths. Concurrently, academic departments lack lightweight, real-time visibility into which programs students are actively exploring, recommending, and bookmarking.

### Core Deliverables & Objectives
1. **Program Discovery Quiz:** Guide prospective and current students through a structured multi-page interest and subject-strength assessment, scoring against 7 canonical `ProgramTag` dimensions to surface tailored program recommendations, popular minor pairings, and starter courses.
2. **Degree Path Planner & Program Browser:** Provide a searchable catalog of Laurier majors, minors, and options paired with an interactive requirement checklist that tracks completed vs. remaining credits without double-counting courses across requirement groups.
3. **Program Detail & Career Outcome Explorer:** Surface program summaries, credit progress, bookmarking, enrollment context, and curated career outcomes (job titles and industries) on a unified program detail screen.
4. **Student Home Dashboard & Role-Guarded Admin Analytics:** Present Laurier-wide faculty and program enrollment statistics on the student home screen, and protect an Admin Interest Analytics dashboard behind a department PIN (`1911`) displaying live ranked metrics, saved quiz insights, and a one-tap demo reset utility.

---

## 3. Scope Statement & Evolution from Blueprint

### In Scope (Delivered)
- Role-based entry screen (`WelcomeActivity`) separating **Student** (`ROLE_STUDENT`) and **Admin** (`ROLE_ADMIN`, PIN `1911`) flows via `SessionRoleManager`.
- 35-question, 5-page **Program Discovery Quiz** (`QuizActivity` & `QuizResultsActivity`) with Demo Fill presets, rotation state preservation, future vs. current student branching, and persistent `QuizAttempt` storage.
- **Home Dashboard** (`DashboardActivity`) showing saved programs, Fall 2026 Laurier undergraduate/graduate totals, faculty enrollment bars, most popular majors/minors, and real-time search filtering.
- **Degree Path Planner** (`ProgramPickerActivity` & `PlannerActivity`) covering 80 majors, 40 minors, and 5 options with year-by-year major filtering, non-overlapping credit allocation, advisory prerequisite/GPA notes, and subject registration counts.
- **Program Detail & Career Outcomes** (`MinorDetailActivity` & `CareerOutcomeAdapter`) with live progress bars, bookmark toggling, `viewCount` tracking, and 135 career outcome records.
- **Admin Interest Analytics** (`AdminAnalyticsActivity`) with `onCreate()` role-guard enforcement, filterable ranked `ListView` (Most Viewed, Most Recommended, Most Bookmarked), tappable rows to program details, saved **Quiz Insights**, custom confirmation dialog for **Reset Demo Data**, and `Snackbar` feedback.

### Blueprint-to-Current Evolution
During implementation, the team preserved the blueprint's 3-Tier MVC architecture, `NavContract`, and `PathwaysRepository` boundaries while significantly expanding data fidelity and functionality beyond the initial MVP specification:

| Area | Original Blueprint Spec | Current Implemented State |
|---|---|---|
| **Catalog Dataset** | 8 hardcoded Laurier programs in `DatabaseSeeder` | **125 real programs** (80 Majors, 40 Minors, 5 Options), **2,365 courses**, **135 career outcomes**, and **1,383 requirement groups** seeded from 12 CSV assets |
| **Database Schema** | 6 Room entities (`v1`) | **13 Room entities (`v5`)** with 4 non-destructive migrations (`MIGRATION_1_2` through `MIGRATION_4_5`) and 6 DAOs |
| **Discovery Quiz** | 7-question Likert quiz | **35-question, 5-page quiz** (14 school subjects + 21 activities), future vs. current student branching, major selection, Demo Fill presets, and saved `QuizAttempt` history |
| **Program Discovery / Explore** | Dedicated `ExploreActivity` (`Home`, `Explore`, `Quiz` tabs) | Consolidated into **Planner tab** (`ProgramPickerActivity` + `PlannerActivity`) with search, type filter chips, per-program progress, plus Home Dashboard search (`Home`, `Quiz`, `Planner` tabs) |
| **Enrollment Analytics** | Not in original blueprint | Integrated **Fall 2026 Registrar's Report** data (`tools/build_enrollment_data.py`) powering Home faculty bars, program headcounts, popular minor pairings, and subject registrations |
| **Admin Insights** | Ranked View / Recommend / Bookmark counters + Reset | Expanded with filterable `ListView`, tappable detail navigation, custom Reset dialog, `Snackbar` feedback, and **Quiz Insights** (attempt count, top interest, per-tag averages) |

### Out of Scope / Current Limitations
- **Concentrations:** Not yet included in the CSV catalog (currently covers Majors, Minors, and Options).
- **Automated Prerequisite / GPA Enforcement:** Complex prerequisite DAGs, multi-term timetables, and grade/GPA rules are intentionally omitted from MVP scope and surfaced as advisory notes instead.
- **Quiz Tie Granularity:** Programs sharing identical `ProgramTag` sets receive identical quiz match percentages and are tie-broken by Laurier student enrollment.
- **Cloud Synchronization:** All persistence runs locally on-device in Room SQLite; there is no remote backend or multi-device sync.

---

## 4. System Architecture & Technical Specifications

### Architectural Overview
Laurier Pathways adheres to the textbook **3-Tier MVC + Multi-Activity** pattern aligned with *Android for Java Programmers* (Prof. Mawlood-Yunis):

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                    VIEW LAYER (ui/* + res/layout/*)                     │
│  Welcome · Dashboard · Quiz · QuizResults · ProgramPicker · Planner     │
│  MinorDetail & Careers · AdminAnalytics (Role-Guarded)                  │
│  Shared Chrome: NavContract · BottomNavHelper (REORDER_TO_FRONT)        │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ User inputs, rotation Bundles, role checks
┌───────────────────────────────────▼─────────────────────────────────────┐
│          MIDDLE / CONTROLLER LAYER (controller/* — Pure Java)           │
│  QuizScorer · QuizQuestionBank · QuizRecommender · QuizPresets          │
│  QuizInsightsCalculator · ProgressCalculator · RequirementText          │
│  CourseTagMap · EnrollmentStats · SessionRoleManager (SharedPreferences)│
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ Async DataCallback<T> over ExecutorService
┌───────────────────────────────────▼─────────────────────────────────────┐
│             DATA ACCESS LAYER (data/repository/*)                       │
│  PathwaysRepository (Interface) ──► RoomPathwaysRepository              │
│  Single-thread ExecutorService + deterministic ensureSeeded()           │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ 6 Room DAOs
┌───────────────────────────────────▼─────────────────────────────────────┐
│             PERSISTENCE LAYER (data/db/* + data/model/*)                │
│  AppDatabase (Room SQLite v5, 13 Entities, 4 Migrations)                │
│  DatabaseSeeder + CsvReader ◄── 12 CSV Assets (Calendar & Registrar)    │
└─────────────────────────────────────────────────────────────────────────┘
```

### Architectural Trade-Off Decisions

| Decision Area | Chosen Design | Alternative Considered | Rationale |
|---|---|---|---|
| **Navigation** | Pure Multi-Activity + `FLAG_ACTIVITY_REORDER_TO_FRONT` | Single-Activity + Fragments | Isolates every screen into dedicated Java/XML files to eliminate merge conflicts while preventing duplicate back-stack thrashing on tab switches. |
| **Rotation State** | `onSaveInstanceState(Bundle)` in stateful screens | Jetpack `ViewModel` | Matches textbook Chapter 5 patterns; preserves quiz answers/page, planner scroll/expanded row/year chip, and prevents duplicate view-count increments on rotation. |
| **Client Pattern** | 3-Tier MVC (View / Controller / Repository) | MVVM (`ViewModel` + `LiveData`) | Keeps domain logic (`QuizScorer`, `ProgressCalculator`, `QuizRecommender`) as pure, fast, JUnit-testable Java classes. |
| **Data Storage** | Offline-first Room SQLite + CSV `DatabaseSeeder` | External REST API + Cloud DB | Zero deployment or network risk; supports full relational joins, migrations, and instant local analytics updates. |
| **Concurrency** | Single-thread `ExecutorService` + main-looper `DataCallback<T>` | Main-thread DB queries / `AsyncTask` | Avoids UI jank and deprecated `AsyncTask` while serializing `ensureSeeded()` deterministically before any read/write. |

### Technology Stack
- **Language & Build:** Java 11 · Android Gradle Plugin `9.3.3` · Kotlin DSL (`build.gradle.kts`)
- **Android SDK:** `minSdk = 29` (Android 10) · `compileSdk = 36` · `targetSdk = 36`
- **UI & Libraries:** AndroidX AppCompat `1.8.0`, Material Components `1.14.0`, ConstraintLayout `2.2.2`, RecyclerView `1.4.0`
- **Persistence:** AndroidX Room `2.7.0` (`room-runtime`, `room-compiler`, `room-testing`)
- **Testing:** JUnit `4.13.2`, Mockito `5.11.0`, AndroidX Test Ext JUnit `1.3.0`, Espresso `3.7.0`
- **Data Tooling:** Python 3 (`tools/build_enrollment_data.py`)

### Package & Directory Structure

```text
LaurierPathway2/
├── app/src/main/
│   ├── AndroidManifest.xml                  # Registers PathwaysApp + all 8 Activities
│   ├── assets/                              # 12 CSV datasets (2026/27 Calendar & Fall 2026 Registrar)
│   ├── java/com/example/laurierpathway/
│   │   ├── PathwaysApp.java                 # Singleton AppDatabase & PathwaysRepository provider
│   │   ├── controller/                      # Pure Java scoring, progress, enrollment & role logic
│   │   ├── data/
│   │   │   ├── model/                       # 13 Room @Entity classes, ProgramTag & DTOs
│   │   │   ├── db/                          # AppDatabase (v5), 6 DAOs, CsvReader, DatabaseSeeder
│   │   │   └── repository/                  # DataCallback, PathwaysRepository, RoomPathwaysRepository
│   │   └── ui/
│   │       ├── common/                      # NavContract, BottomNavHelper, BackNav
│   │       ├── welcome/                     # WelcomeActivity (Student / Admin PIN 1911 gate)
│   │       ├── dashboard/                   # DashboardActivity (Home enrollment + saved programs)
│   │       ├── quiz/                        # QuizActivity & QuizResultsActivity
│   │       ├── planner/                     # ProgramPickerActivity, PlannerActivity & Adapters
│   │       ├── detail/                      # MinorDetailActivity & CareerOutcomeAdapter
│   │       └── admin/                       # AdminAnalyticsActivity (Role-guarded analytics)
│   └── res/                                 # XML layouts, Laurier Purple/Gold theme tokens, strings
├── app/src/test/java/.../                   # 17 JUnit 4 + Mockito unit test suites (183 tests)
├── app/src/androidTest/java/.../            # 2 Instrumented test suites (3 tests, incl. DB migration)
└── tools/build_enrollment_data.py           # Rebuilds enrollment CSVs from Laurier Registrar's Report
```

---

## 5. Data Model & Internal Contracts

### Normalized Room Database Schema (`AppDatabase`, Version 5)
Shared courses (e.g., `CP104`, `BU111`, `MA122`) are stored once in `courses` and linked via junction tables so completing a course updates progress consistently across every program.

| Domain Group | Room Entities (`tableName`) | Purpose |
|---|---|---|
| **Core Catalog & Progress (Blueprint v1)** | `Program` (`programs`), `Course` (`courses`), `ProgramCourseCrossRef` (`program_course_cross_ref`), `CareerOutcome` (`career_outcomes`), `StudentCourseProgress` (`student_course_progress`), `StudentBookmark` (`student_bookmarks`) | Normalized catalog, many-to-many course links, career outcomes, student progress, bookmarks, and live `viewCount` / `recommendCount` / `bookmarkCount` counters. |
| **Degree Path Planner (v2–v3)** | `RequirementGroup` (`requirement_groups`), `RequirementGroupCourse` (`requirement_group_courses`) | Credit-based requirement rules (specific courses, subject/level pools, year-by-year major groupings) evaluated by `ProgressCalculator`. |
| **Quiz Analytics (v4)** | `QuizAttempt` (`quiz_attempts`) | Persists completed quiz responses, tag scores, and top matches for Admin Quiz Insights across restarts. |
| **Registrar Enrollment (v5)** | `FacultyEnrollment` (`faculty_enrollment`), `ProgramEnrollment` (`program_enrollment`), `MinorPairing` (`minor_pairings`), `SubjectRegistration` (`subject_registrations`) | Official Fall 2026 Laurier student counts by faculty/program, common major–minor pairings, and term course registrations by subject. |

### Canonical `ProgramTag` Vocabulary
Shared across `DatabaseSeeder`, `QuizQuestionBank`, `QuizScorer`, `QuizPresets`, and `QuizInsightsCalculator` to prevent string drift:
- `TECH` · `DESIGN` · `DATA` · `BUSINESS` · `SCIENCE` · `ARTS` · `HEALTH`

### Activity Intent Contract (`NavContract.java`)

| Constant | Java Type | Producer(s) | Consumer | Purpose |
|---|---|---|---|---|
| `EXTRA_PROGRAM_ID` | `String` | `DashboardActivity`, `QuizResultsActivity`, `ProgramPickerActivity`, `MinorDetailActivity`, `AdminAnalyticsActivity` | `MinorDetailActivity`, `PlannerActivity` | Identifies target program to load details, checklist, or increment `viewCount`. |
| `EXTRA_MATCH_IDS` | `ArrayList<String>` | `QuizActivity` | `QuizResultsActivity` | Ordered list of top recommended `programId`s. |
| `EXTRA_MATCH_SCORES` | `int[]` | `QuizActivity` | `QuizResultsActivity` | Parallel match percentages (`0–100`) for top recommendations. |
| `EXTRA_QUIZ_RESPONSES` | `int[]` | `QuizActivity` | `QuizResultsActivity` | Full 35-item answer vector for interest/subject summaries and course suggestions. |
| `EXTRA_ENROLLED_MAJOR` | `String` (optional) | `QuizActivity` | `QuizResultsActivity` | Current student's selected major (enables Registrar minor-pairing recommendations). |
| `EXTRA_INITIAL_TYPE` | `String` (optional) | `DashboardActivity` | Program catalog views | Pre-selects a program type filter chip. |

### Role Isolation Guard (`SessionRoleManager`)
- Persists `ROLE_STUDENT` vs. `ROLE_ADMIN` in `SharedPreferences` (`laurier_pathways_session`).
- Admin login on `WelcomeActivity` verifies department PIN **`1911`**.
- `AdminAnalyticsActivity.onCreate()` verifies `roleManager.isAdmin()` **before** `setContentView()`, immediately redirecting unauthorized launches back to `WelcomeActivity`.

---

## 6. Team Roles, Governance & Collaboration Protocol

### 5-Person Ownership Split (from Blueprint)

| Role | Assigned Issues | Primary Deliverable Ownership |
|---|---|---|
| **Teammate A** | `#1`, `#2`, `#3`, `#12` | Project setup, `NavContract`, Room schema & CSV `DatabaseSeeder`, async `RoomPathwaysRepository`, `SessionRoleManager`, `WelcomeActivity`, E2E QA & Demo Script. |
| **Teammate B** | `#4`, `#5` | `QuizScorer`, `QuizQuestionBank`, `QuizRecommender`, rotation-safe `QuizActivity`, `QuizResultsActivity`, and recommendation tracking. |
| **Teammate C** | `#6`, `#11` | Program catalog browsing/filtering (`ProgramPickerActivity` / search & filter chips), empty states, input validation, and `Snackbar`/`Toast` error handling. |
| **Teammate D** | `#7`, `#8` | `ProgressCalculator`, `MinorDetailActivity` & `PlannerActivity` interactive course checklist, live credit progress bar, bookmarking, and `CareerOutcomeAdapter`. |
| **Teammate E** | `#9`, `#10` | `DashboardActivity`, role-guarded `AdminAnalyticsActivity` (ranked `ListView`, filter, Quiz Insights, Reset Demo Data), and JUnit 4 + Mockito unit tests. |

### Git & Shared-File Merge Protocol
1. **`AndroidManifest.xml` Stability:** Core Activities are declared upfront so feature branches minimize manifest edits.
2. **Feature-Prefixed String Resources:** Strings in `res/values/strings.xml` follow screen prefixes (`welcome_*`, `quiz_*`, `planner_*`, `detail_*`, `admin_*`) to avoid key collisions.
3. **Short-Lived Feature Branches & PR Gate:** Branch from `main` using `feat/issue-<id>-<slug>` and verify `./gradlew test` passes cleanly before merging.

---

## 7. Milestones, Backlog & Current Delivery Status

### Milestone Schedule

| Milestone | Target Date | Scope | Status |
|---|---|---|---|
| **Milestone 1: Foundation** | Nov 22 | Issues `#1`–`#3`: Gradle/Room setup, Manifest, `NavContract`, `DatabaseSeeder`, `RoomPathwaysRepository`, `SessionRoleManager`, `WelcomeActivity` | **Complete** |
| **Milestone 2: Core Features (E2E)** | Nov 27 | Issues `#4`–`#9`: Quiz & Results, Program Catalog/Planner, Detail Checklist & Careers, Dashboard & Admin Analytics | **Complete** |
| **Milestone 3: QA, Polish & Feature Freeze** | Dec 5 | Issues `#10`–`#12`: Unit test suite, error/empty-state polish, E2E QA & Demo Walkthrough Script | **Near Complete** (`#10`–`#11` complete; `#12` walkthrough script pending) |
| **Final Demo Recording** | Dec 7 | Under-3-minute E2E Student → Admin → Reset Demo walkthrough | **Ready for Verification** |

### Complete 12-Issue Backlog Tracker

| Issue | Milestone | Owner | Deliverable | Status | Current Implementation Notes |
|---|---|---|---|---|---|
| **#1** | M1 | Teammate A | Project Setup, Manifest, `NavContract` & Shared UI Chrome | **Done** | Gradle dependencies, Laurier Purple/Gold tokens, 8 Activities in Manifest, `NavContract`, `BottomNavHelper`, `BackNav`. |
| **#2** | M1 | Teammate A | Room Schema, `ProgramTag`, DAOs & Laurier Seed Data | **Done** | Expanded to 13 entities (`v5`), 6 DAOs, 4 migrations, and 12 CSV datasets (125 real programs + Fall 2026 enrollment). |
| **#3** | M1 | Teammate A | Async Repository & Role Session Guard | **Done** | `RoomPathwaysRepository` (single-thread `ExecutorService`, deterministic `ensureSeeded()`, `resetDemoData()`), `SessionRoleManager`, `WelcomeActivity`. |
| **#4** | M2 | Teammate B | Pure Java Quiz Engine & Rotation-Safe Quiz UI | **Done** | Expanded to 35-question, 5-page `QuizActivity` with `onSaveInstanceState`, `QuizQuestionBank`, `QuizScorer`, `QuizPresets` demo fill. |
| **#5** | M2 | Teammate B | Quiz Summary Results & Recommendation Tracking | **Done** | `QuizResultsActivity` & `QuizRecommender` (future vs. current student tracks, minor pairings, course suggestions, `recommendCount` + `QuizAttempt` persistence). |
| **#6** | M2 | Teammate C | Program Catalog Search & Filter Chips | **Done (Evolved)** | Consolidated into `ProgramPickerActivity` (Planner tab: search bar, Major/Minor/Option chips, progress per program) + `DashboardActivity` search filter. |
| **#7** | M2 | Teammate D | Degree Progress Calculator & Course Checklist | **Done** | `ProgressCalculator`, `MinorDetailActivity`, and `PlannerActivity` (year filter chips, non-overlapping credit allocation, live Room updates). |
| **#8** | M2 | Teammate D | Career Outcome Explorer Section | **Done** | `CareerOutcomeAdapter` + `item_career_outcome.xml` inside `MinorDetailActivity` backed by 135 career outcomes. |
| **#9** | M2 | Teammate E | Student Dashboard, Admin Analytics & Demo Reset | **Done** | `DashboardActivity` (enrollment overview + saved programs) & `AdminAnalyticsActivity` (role guard, ranked `ListView`, filter, Quiz Insights, custom Reset dialog). |
| **#10** | M3 | Teammate E | JUnit 4 & Mockito Unit Test Suite | **Done** | **17 unit test files (183 `@Test` methods)** + **2 instrumented test files (3 `@Test` methods)** covering scoring, progress, seeding, repository, migrations, role guard, dashboard, and admin analytics. |
| **#11** | M3 | Teammate C | Error Handling, Empty States & Input Validation | **Done** | Empty-state handling, `Snackbar`/`Toast` error feedback, PIN validation, null-safety guards, and rotation safety across Activities. |
| **#12** | M3 | Teammate A | End-to-End QA & Demo Walkthrough Script | **In Progress** | Project Charter consolidated in `README.md`; `docs/demo_script.md` and final <3-min emulator dry-run remaining. |

---

## 8. Quality Assurance & Risk Register

### Textbook QA Verification Checklist
Aligned with *Android for Java Programmers* (Chapters 3, 4, 5, 8, 11):
- **Demo Reset Utility (Ch. 8):** Custom confirmation dialog in `AdminAnalyticsActivity` invoking `repository.resetDemoData()` restores baseline counters, bookmarks, progress, and clears saved quiz attempts in one tap between demo takes.
- **Database Integrity (Ch. 11.4.6):** Verified via `DatabaseSeederTest`, `RequirementSeedingTest`, `EnrollmentDataTest`, and instrumented `PlannerDatabaseTest` (testing `AppDatabase` migrations without wiping student data).
- **Consistent Logging & User Feedback (Ch. 3.4 & 4.3):** Every Activity defines `TAG = ActivityName.class.getSimpleName()` and surfaces validation/repository errors via `Snackbar` or `Toast`.
- **Configuration Change Survival (Ch. 5.3.4):** `QuizActivity` preserves answers, page index, preset, student type, and major across rotation; `PlannerActivity` preserves expanded group, year chip, and scroll position; `MinorDetailActivity` guards `incrementViewCount()` with `savedInstanceState == null`.
- **Automated Testing (Ch. 4.4):** 183 JUnit 4 / Mockito unit tests across 17 suites runnable offline via `./gradlew test`.

### Risk Register

| Risk | Impact | Mitigation |
|---|---|---|
| **Parallel merge conflicts across 5 teammates** | Medium | Standalone Activity per screen, `NavContract` constants, and screen-prefixed `strings.xml` keys. |
| **Database seeding race condition on cold launch** | High | Single-thread `ExecutorService` in `RoomPathwaysRepository` executes deterministic `ensureSeeded()` before any query. |
| **Schema upgrades wiping student progress** | Medium | Explicit `MIGRATION_1_2` through `MIGRATION_4_5` registered in `AppDatabase` and covered by `PlannerDatabaseTest`. |
| **Unauthorized student entry to Admin Analytics** | High | `SessionRoleManager.isAdmin()` enforced at the top of `AdminAnalyticsActivity.onCreate()` before `setContentView()`. |
| **Dirty state between live demo takes** | Low | One-tap **Reset Demo Data** action in `AdminAnalyticsActivity` + **Demo Fill** presets in `QuizActivity`. |
| **Stale enrollment statistics in future academic years** | Low | Repeatable Python generator (`tools/build_enrollment_data.py <YEAR>`) pulls official Laurier Registrar CSVs. |

---

## 9. Getting Started, Usage & Maintenance

### How to Run
1. Open the project in **Android Studio**.
2. Start an emulator running **Android 10 (API 29) or newer**.
3. Click **Run**.

On the launch screen (`WelcomeActivity`):
- Tap **Continue as Student** to enter the Home Dashboard, Program Discovery Quiz, and Degree Path Planner.
- Enter PIN **`1911`** and tap **Admin** to open the Admin Interest Analytics Dashboard.

### How the Quiz Works
- **Step 0:** Asks *"Are you already a Laurier student?"* (Current students pick their existing major from a dropdown.)
- **35 Questions across 5 Pages:** 14 school subject-strength questions (pages 1–2) + 21 activity-interest questions (pages 3–5), each mapped to one of the 7 canonical interests (`Tech`, `Design`, `Data`, `Business`, `Science`, `Arts`, `Health`).
- **Scoring & Matching:**
  1. Each interest is normalized to `0–100%`.
  2. Each program's match score is the average of the student's scores for that program's `ProgramTag`s (e.g., Tech 90% + Data 70% = 80% for Computer Science Minor).
  3. **Future students** see their top 3 Majors and top 3 Minors/Options. **Current students** see their top 3 Minors/Options (excluding their own subject) plus the minors most commonly paired with their major in the Registrar's Report.
  4. Ties are broken by student enrollment headcount.
- **Demo Fill:** Tap the **Demo Fill** button at the top of the quiz to populate answers for a chosen interest profile in one tap.

### Updating Registrar Enrollment Data
When a new Fall Registrar's Report is published by Wilfrid Laurier University, regenerate the four `enrollment_*.csv` assets from the project root and rebuild the app:

```bash
python3 tools/build_enrollment_data.py 2027
```

### Running Tests
Run all 17 unit test suites (183 tests) from the project root:

```bash
./gradlew test
```

Run instrumented database and UI tests on a connected device or emulator:

```bash
./gradlew connectedAndroidTest
```
