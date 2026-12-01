package com.example.laurierpathway.data.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ProgramWithDetails {
    public Program program;
    public List<Course> courses = new ArrayList<>();
    public List<CareerOutcome> careerOutcomes = new ArrayList<>();
    public Set<String> completedCourseCodes = new HashSet<>();
    public boolean isBookmarked;

    public ProgramWithDetails() {}

    public ProgramWithDetails(Program program, List<Course> courses,
                              List<CareerOutcome> careerOutcomes,
                              Set<String> completedCourseCodes,
                              boolean isBookmarked) {
        this.program = program;
        this.courses = courses != null ? courses : new ArrayList<>();
        this.careerOutcomes = careerOutcomes != null ? careerOutcomes : new ArrayList<>();
        this.completedCourseCodes = completedCourseCodes != null ? completedCourseCodes : new HashSet<>();
        this.isBookmarked = isBookmarked;
    }
}
