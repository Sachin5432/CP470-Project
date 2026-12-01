"""
Builds the enrollment CSV files in app/src/main/assets/ from Laurier's Registrar's Report.

Source: https://www.wlu.ca/about/public-accountability/registrars-report/index.html
Reports used (Fall term):
  A1  Summary of Registered Students by Faculty and Level
  A7  Registration by Full-Time and Part-Time Students by Year and by Program
  C2  Course registrations by subject

Run it from the project folder:
    python tools/build_enrollment_data.py            (uses Fall 2026)
    python tools/build_enrollment_data.py 2027        (uses Fall 2027)

It writes four files:
  enrollment_faculty.csv         students in each faculty
  enrollment_programs.csv        students in each major, minor and option in the app
  enrollment_minor_pairings.csv  how many students in each major take each minor
  enrollment_subjects.csv        course registrations for each subject code
"""

import csv
import io
import re
import sys
import urllib.request
from collections import defaultdict

YEAR = sys.argv[1] if len(sys.argv) > 1 else "2026"
BASE = ("https://www.wlu.ca/about/public-accountability/registrars-report/"
        "assets/csv-files/" + YEAR + "/fall/")
ASSETS = "app/src/main/assets/"


def download(report):
    """Downloads one report (for example "a7") and returns its rows."""
    url = BASE + report + "-en-ca.csv"
    print("Downloading", url)
    with urllib.request.urlopen(url) as response:
        text = response.read().decode("utf-8-sig", errors="replace")
    return list(csv.reader(io.StringIO(text)))


def number(text):
    """Turns "1,234" or "" into a whole number."""
    text = (text or "").replace(",", "").strip()
    return int(text) if text.isdigit() else 0


def simple_name(text):
    """Lower case, "&" as "and", no punctuation, single spaces."""
    text = text.lower().replace("&", "and").replace("'", "")
    text = re.sub(r"[^a-z0-9 ]", " ", text)
    return " ".join(text.split())


def write_csv(file_name, header, rows):
    with open(ASSETS + file_name, "w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f)
        writer.writerow(header)
        writer.writerows(rows)
    print("Wrote", len(rows), "rows to", file_name)


# ---------------------------------------------------------------- our programs

programs = list(csv.DictReader(open(ASSETS + "programs.csv", encoding="utf-8")))

# Majors by degree: "Honours BA Psychology" is ("BA", "psychology").
majors_by_degree = defaultdict(dict)
for p in programs:
    if p["type"] != "MAJOR":
        continue
    title = p["title"]
    if title.startswith("Honours BA "):
        majors_by_degree["BA"][simple_name(title[len("Honours BA "):])] = p["programId"]
    elif title.startswith("Honours BSc "):
        majors_by_degree["BSC"][simple_name(title[len("Honours BSc "):])] = p["programId"]

# The registrar's degree names, and which group of our majors they use.
DEGREES = {
    "Honours Bachelor of Arts": "BA",
    "Honours Bachelor of Science": "BSC",
}

# Degrees where the whole degree is one program in the app.
WHOLE_DEGREE_PROGRAMS = {
    ("Hon Bachelor of Business Admin", "Business Administration"): "MAJ_HBUSINESS_ADMINISTRATION_BBA",
    ("Hons Bachelor of Kinesiology", "Kinesiology"): "MAJ_HBKINESIOLOGY",
    ("Hons Bachelor of Social Work", "Social Work"): "MAJ_HBSOCIAL_WORK_FOUR_YEAR_PROGRAM",
    ("Honours Bachelor of Music", "Music"): "MAJ_HBMUSIC",
    ("Hons Bachelor of Music Therapy", "Music Therapy"): "MAJ_BMUSIC_THERAPY",
    ("Honours Bachelor of Design", "User Experience Design"): "MAJ_HBDESIGN",
    ("Hons Bachelor of Bus Tech Mgmt", "Business Technology Management"):
        "MAJ_HBBUSINESS_TECHNOLOGY_MANAGEMENT_MILTON",
    ("Hons Bach of Arts and Science", "Applied Health Sciences"):
        "MAJ_HBARTS_AND_SCIENCE_IN_APPLIED_HEALTH_SCIENCES",
}

# Minors and options: "Psychology Minor" is "psychology", "Management Option" stays as it is.
minor_ids = {}
for p in programs:
    if p["type"] == "MINOR":
        minor_ids[simple_name(p["title"].replace(" Minor", ""))] = p["programId"]
    elif p["type"] == "OPTION":
        minor_ids[simple_name(p["title"])] = p["programId"]

# Names the registrar shortens too much to match by their first letters.
NAME_FIXES = {
    "economics and financial mgmt": "economics and financial management",
    "christianity interfaith ce": "christianity interfaith dialogue and community engagement",
    "social entrepreneur and innovatn": "social entrepreneurship",
}


def find_by_start(name, choices):
    """
    The registrar cuts long names short ("Archaeology and Heritage St").
    Finds the shortest name in choices that starts with the given name.
    """
    name = simple_name(name)
    name = NAME_FIXES.get(name, name)
    if name in choices:
        return choices[name]
    matches = [key for key in choices if key.startswith(name)]
    if not matches:
        return None
    return choices[min(matches, key=len)]


def find_majors(degree, major_names):
    """The app's program ids for one row of majors. A joint program like
    "Computer Science and Mathematics" counts once, not as two majors."""
    if not major_names:
        return []
    if (degree, major_names[0]) in WHOLE_DEGREE_PROGRAMS:
        return [WHOLE_DEGREE_PROGRAMS[(degree, major_names[0])]]
    group = DEGREES.get(degree)
    if group is None:
        return []
    choices = majors_by_degree[group]
    if len(major_names) == 2:
        joint_name = simple_name(major_names[0]) + " and " + simple_name(major_names[1])
        if joint_name in choices:
            return [choices[joint_name]]
    found = []
    for name in major_names:
        program_id = find_by_start(name, choices)
        if program_id is not None and program_id not in found:
            found.append(program_id)
    return found


def find_minor(name):
    return find_by_start(name, minor_ids)


# ---------------------------------------------------------------- A7: students by program

students = defaultdict(int)       # program id -> students
new_students = defaultdict(int)   # program id -> new first year students
pairings = defaultdict(int)       # (major id, minor id) -> students
unmatched = defaultdict(int)

level = degree = ""
for row in download("a7")[2:]:
    if len(row) < 21:
        continue
    if row[1].strip():
        level = row[1].strip()
    if row[2].strip():
        degree = row[2].strip()
    if level != "UG" or "Total" in row[2] + row[3]:
        continue

    count = number(row[20])          # GRAND TOTAL
    first_years = number(row[4]) + number(row[12])   # Year 1 New, full time and part time
    spec = row[3]

    # "M1:Computer Science  N1:Psychology" -> majors ["Computer Science"], minors ["Psychology"]
    major_names = [m.strip() for m in re.findall(r"M\d:(.*?)(?=\s+[MN]\d:|\s{2,}|COOP|$)", spec)]
    minor_names = [m.strip() for m in re.findall(r"N\d:(.*?)(?=\s+[MN]\d:|\s{2,}|COOP|$)", spec)]

    row_majors = find_majors(degree, major_names)
    row_minors = []
    for name in minor_names:
        minor_id = find_minor(name)
        if minor_id is None:
            unmatched["minor: " + name] += count
        elif minor_id not in row_minors:
            row_minors.append(minor_id)

    for major_id in row_majors:
        students[major_id] += count
        new_students[major_id] += first_years
        for minor_id in row_minors:
            pairings[(major_id, minor_id)] += count
    for minor_id in row_minors:
        students[minor_id] += count

write_csv("enrollment_programs.csv", ["programId", "students", "newStudents"],
          sorted([pid, students[pid], new_students[pid]] for pid in students))
write_csv("enrollment_minor_pairings.csv", ["majorId", "minorId", "students"],
          sorted([major, minor, n] for (major, minor), n in pairings.items()))

# ---------------------------------------------------------------- A1: students by faculty

FACULTY_NAMES = {
    "Faculty of Arts": "Arts",
    "Faculty of Education": "Education",
    "Faculty of Human & Social Sciences": "Human and Social Sciences",
    "Faculty of Liberal Arts": "Liberal Arts",
    "Faculty of Music": "Music",
    "Faculty of Science": "Science",
    "Hallman Faculty of Social Work": "Social Work",
    "Intl Policy & Governance": "International Policy and Governance",
    "Lazaridis School of Business and Economics": "Business and Economics",
    "Martin Luther University Coll": "Martin Luther University College",
}

a1 = download("a1")
faculty_row, campus_row = a1[0], a1[1]
# The rows are always in this order.
undergrad_full_row, undergrad_part_row, undergrad_total_row = a1[2], a1[3], a1[4]
graduate_total_row, grand_total_row = a1[7], a1[8]

faculty_rows = []
current = ""
for col in range(2, len(campus_row)):
    if faculty_row[col].strip():
        current = faculty_row[col].strip()
    if campus_row[col].strip() != "Total" or current not in FACULTY_NAMES:
        continue
    undergrad_full = number(undergrad_full_row[col])
    undergrad_part = number(undergrad_part_row[col])
    undergrad_total = number(undergrad_total_row[col])
    graduate_total = number(graduate_total_row[col])
    total = number(grand_total_row[col])
    faculty_rows.append([FACULTY_NAMES[current], undergrad_full, undergrad_part,
                         undergrad_total, graduate_total, total])

write_csv("enrollment_faculty.csv",
          ["faculty", "undergradFullTime", "undergradPartTime", "undergradTotal",
           "graduateTotal", "total"], faculty_rows)

# ---------------------------------------------------------------- C2: registrations by subject

SUBJECT_CODES = {
    "Anthropology": "AN", "Archaeology": "AR", "Biology": "BI", "Business": "BU",
    "Chemistry": "CH", "ChrSt/GlbCit": "GC", "Communic St": "CS", "Computing": "CP",
    "Criminology": "CC", "Cultural St": "KS", "Data Science": "DATA", "Digital Hum": "DH",
    "Economics": "EC", "English": "EN", "Film Stds": "FS", "French": "FR",
    "Geography": "GG", "Geog&Enviro": "GESC", "Geology": "GL", "Global Std": "GS",
    "Health Sci": "HS", "Health Stds": "HE", "History": "HI", "Human Rights": "HR",
    "HumanBio": "HN", "IndigenousSt": "ID", "International Education": "INED",
    "Kin & PhysEd": "KP", "Law&Society": "LY", "Leadership": "OL", "Mathematics": "MA",
    "Medieval St": "ML", "Music": "MU", "Music-Academic Studies": "MUAC",
    "Music-Business": "MUBU", "Music-Community Mus & Educ": "MUCE",
    "Music-Composition": "MUCP", "Music-Ensemble": "MUEN", "Music-Minor": "MUMI",
    "Music-Performance Studio": "MUPS", "Music-Skills & Techniques": "MUST",
    "Muslim St": "MZ", "Nrth Amer St": "NO", "Philosophy": "PP", "Physics": "PC",
    "Pol Science": "PO", "Policing": "PD", "Psychology": "PS", "Public Safe": "SAFE",
    "Religion&Ct": "RE", "Sanskrit": "SKRT", "SocEntrepren": "SE",
    "Social and Environ Justice": "SOJE", "Social Work": "SK", "Sociology": "SY",
    "Spanish": "SP", "Statistics": "ST", "User Ex Dsgn": "UX", "Water Sci": "WASC",
    "Women'S Std": "WS", "Youth&Child": "YC",
}

registrations = defaultdict(int)
for row in download("c2")[2:]:
    if row and row[0].strip() in SUBJECT_CODES:
        registrations[SUBJECT_CODES[row[0].strip()]] += number(row[-1])

write_csv("enrollment_subjects.csv", ["subject", "registrations"],
          sorted([code, n] for code, n in registrations.items()))

if unmatched:
    print("Not in the app (skipped):")
    for name, n in sorted(unmatched.items(), key=lambda x: -x[1]):
        print("  ", name, n)
