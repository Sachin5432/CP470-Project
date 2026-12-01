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
        this.isBookmarked = isBookmarked;
        if (courses != null) {
            this.courses = courses;
        }
        if (careerOutcomes != null) {
            this.careerOutcomes = careerOutcomes;
        }
        if (completedCourseCodes != null) {
            this.completedCourseCodes = completedCourseCodes;
        }
    }
}
