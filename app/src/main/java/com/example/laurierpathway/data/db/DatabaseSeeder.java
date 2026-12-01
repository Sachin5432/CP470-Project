package com.example.laurierpathway.data.db;

import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.ProgramTag;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class DatabaseSeeder {

    private DatabaseSeeder() {}

    public static void seed(AppDatabase db) {
        seed(db.programDao(), db.courseDao(), db.analyticsDao());
    }

    public static void seed(ProgramDao programDao, CourseDao courseDao, AnalyticsDao analyticsDao) {
        programDao.clearAllBookmarks();
        courseDao.clearAllCourseProgress();
        programDao.clearAllCareerOutcomes();
        programDao.clearAllCrossRefs();
        programDao.clearAllPrograms();
        courseDao.clearAllCourses();

        List<Program> programs = Arrays.asList(
            new Program(
                "MINOR_DATA_ANALYTICS",
                "Data Analytics Minor",
                "MINOR",
                "Mathematics & Computer Science",
                "Applied data manipulation, statistical modelling, and predictive analytics.",
                ProgramTag.DATA + "," + ProgramTag.TECH,
                3.0,
                142, 98, 64
            ),
            new Program(
                "MINOR_UX",
                "User Experience Design Minor",
                "MINOR",
                "User Experience Design",
                "Human-centered interaction design, prototyping, and usability research.",
                ProgramTag.DESIGN + "," + ProgramTag.TECH + "," + ProgramTag.ARTS,
                3.0,
                128, 86, 52
            ),
            new Program(
                "CONC_AI_ML",
                "Artificial Intelligence & Machine Learning Concentration",
                "CONCENTRATION",
                "Computer Science",
                "Deep neural networks, natural language processing, computer vision, and applied AI.",
                ProgramTag.TECH + "," + ProgramTag.DATA,
                3.0,
                165, 112, 79
            ),
            new Program(
                "CONC_SOFTWARE_ENG",
                "Software Engineering & Architecture Concentration",
                "CONCENTRATION",
                "Computer Science",
                "Large-scale software design, CI/CD pipelines, DevOps, and distributed systems.",
                ProgramTag.TECH + "," + ProgramTag.DESIGN,
                3.0,
                119, 77, 45
            ),
            new Program(
                "OPT_ENTREPRENEURSHIP",
                "Entrepreneurship & Innovation Option",
                "OPTION",
                "Lazaridis School of Business & Economics",
                "New venture creation, product commercialization, and startup strategy.",
                ProgramTag.BUSINESS + "," + ProgramTag.DESIGN,
                3.0,
                94, 61, 38
            ),
            new Program(
                "MINOR_MATH",
                "Mathematics Minor",
                "MINOR",
                "Mathematics",
                "Linear algebra, calculus, and discrete mathematical foundations.",
                ProgramTag.DATA + "," + ProgramTag.SCIENCE,
                3.0,
                88, 54, 31
            ),
            new Program(
                "MINOR_PSYCHOLOGY",
                "Psychology & Cognitive Science Minor",
                "MINOR",
                "Psychology",
                "Human cognition, behavioural research methods, and neuroscience foundations.",
                ProgramTag.SCIENCE + "," + ProgramTag.HEALTH + "," + ProgramTag.ARTS,
                3.0,
                106, 68, 41
            ),
            new Program(
                "OPT_LEADERSHIP",
                "Leadership & Management Option",
                "OPTION",
                "Lazaridis School of Business & Economics",
                "Organizational leadership, team dynamics, and strategic communication.",
                ProgramTag.BUSINESS + "," + ProgramTag.ARTS + "," + ProgramTag.HEALTH,
                3.0,
                76, 49, 27
            )
        );
        programDao.insertPrograms(programs);

        List<Course> courses = Arrays.asList(
            new Course("CP104", "Introduction to Programming", 0.5),
            new Course("CP164", "Data Structures I", 0.5),
            new Course("CP213", "Introduction to Object-Oriented Programming", 0.5),
            new Course("CP317", "Software Engineering", 0.5),
            new Course("CP321", "Data Visualization", 0.5),
            new Course("CP414", "Foundations of Computing", 0.5),
            new Course("CP423", "Text Retrieval and Search Engines", 0.5),
            new Course("CP460", "Applied Cryptography", 0.5),
            new Course("CP468", "Artificial Intelligence", 0.5),
            new Course("DATA200", "Data Analytics", 0.5),
            new Course("MA103", "Calculus I", 0.5),
            new Course("MA122", "Introductory Linear Algebra", 0.5),
            new Course("MA201", "Multivariable Calculus", 0.5),
            new Course("MA205", "Differential Equations I", 0.5),
            new Course("MA222", "Linear Algebra II", 0.5),
            new Course("ST230", "Probability and Statistics for Science", 0.5),
            new Course("UX100", "Design Thinking I: Foundations", 0.5),
            new Course("UX103", "User Interfaces", 0.5),
            new Course("UX200", "Design Thinking II: Process", 0.5),
            new Course("UX300", "Interaction Design", 0.5),
            new Course("BU111", "Understanding the Business Environment", 0.5),
            new Course("BU121", "Functional Areas of the Organization", 0.5),
            new Course("BU288", "Organizational Behaviour I", 0.5),
            new Course("BU352", "Introduction to Marketing Management", 0.5),
            new Course("ENTR200", "The Entrepreneurial Method", 0.5),
            new Course("ENTR300", "Venture Creation", 0.5),
            new Course("PS101", "Introduction to Psychology I", 0.5),
            new Course("PS102", "Introduction to Psychology II", 0.5),
            new Course("PS260", "Introduction to Cognitive Psychology", 0.5),
            new Course("PS261", "Introduction to Learning", 0.5),
            new Course("PS262", "Perception", 0.5),
            new Course("PS370", "Human Neuropsychology", 0.5),
            new Course("OL109", "Communication Skills for Leadership", 0.5),
            new Course("OL200", "Leadership Theory and Practice", 0.5),
            new Course("OL300", "Ethics and Leadership", 0.5),
            new Course("OL401", "Strategic Leadership Capstone", 0.5)
        );
        courseDao.insertCourses(courses);

        List<ProgramCourseCrossRef> refs = new ArrayList<>();
        addRefs(refs, "MINOR_DATA_ANALYTICS", "CP104", "CP164", "MA122", "ST230", "DATA200", "CP321");
        addRefs(refs, "MINOR_UX", "UX100", "UX103", "UX200", "CP104", "PS101", "UX300");
        addRefs(refs, "CONC_AI_ML", "CP104", "CP164", "MA122", "CP321", "CP468", "CP423");
        addRefs(refs, "CONC_SOFTWARE_ENG", "CP104", "CP164", "CP213", "CP317", "CP414", "CP460");
        addRefs(refs, "OPT_ENTREPRENEURSHIP", "BU111", "BU121", "ENTR200", "BU288", "ENTR300", "BU352");
        addRefs(refs, "MINOR_MATH", "MA103", "MA122", "MA201", "MA205", "MA222", "ST230");
        addRefs(refs, "MINOR_PSYCHOLOGY", "PS101", "PS102", "PS260", "PS261", "PS262", "PS370");
        addRefs(refs, "OPT_LEADERSHIP", "BU111", "OL109", "OL200", "BU288", "OL300", "OL401");
        programDao.insertCrossRefs(refs);

        List<CareerOutcome> outcomes = Arrays.asList(
            new CareerOutcome("MINOR_DATA_ANALYTICS", "Data Analyst", "Technology & Finance"),
            new CareerOutcome("MINOR_DATA_ANALYTICS", "Business Intelligence Developer", "Enterprise Analytics"),
            new CareerOutcome("MINOR_UX", "UX Researcher", "Product & Tech"),
            new CareerOutcome("MINOR_UX", "Product Designer", "Digital Media & SaaS"),
            new CareerOutcome("CONC_AI_ML", "Machine Learning Engineer", "AI & Robotics"),
            new CareerOutcome("CONC_AI_ML", "Data Scientist", "Cloud & Applied AI"),
            new CareerOutcome("CONC_SOFTWARE_ENG", "Full-Stack Software Engineer", "Enterprise Software"),
            new CareerOutcome("CONC_SOFTWARE_ENG", "Cloud Solutions Architect", "DevOps & Infrastructure"),
            new CareerOutcome("OPT_ENTREPRENEURSHIP", "Technical Product Manager", "Startups & Venture"),
            new CareerOutcome("OPT_ENTREPRENEURSHIP", "Startup Founder", "Technology & Innovation"),
            new CareerOutcome("MINOR_MATH", "Quantitative Analyst", "FinTech & Banking"),
            new CareerOutcome("MINOR_MATH", "Operations Research Analyst", "Logistics & Science"),
            new CareerOutcome("MINOR_PSYCHOLOGY", "Human Factors Specialist", "Healthcare & HCI"),
            new CareerOutcome("MINOR_PSYCHOLOGY", "Behavioural Insights Researcher", "Public Policy & Health"),
            new CareerOutcome("OPT_LEADERSHIP", "Engineering Project Manager", "Consulting & Management"),
            new CareerOutcome("OPT_LEADERSHIP", "Operations Lead", "Corporate Strategy")
        );
        programDao.insertCareerOutcomes(outcomes);

        long now = System.currentTimeMillis();
        List<StudentCourseProgress> initialProgress = Arrays.asList(
            new StudentCourseProgress("CP104", true, now),
            new StudentCourseProgress("CP164", true, now),
            new StudentCourseProgress("MA122", true, now)
        );
        courseDao.insertCourseProgressList(initialProgress);

        programDao.insertBookmark(new StudentBookmark("MINOR_DATA_ANALYTICS", now));
    }

    private static void addRefs(List<ProgramCourseCrossRef> refs, String programId, String... courseCodes) {
        for (int i = 0; i < courseCodes.length; i++) {
            refs.add(new ProgramCourseCrossRef(programId, courseCodes[i], i < 4));
        }
    }
}
