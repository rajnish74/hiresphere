package com.hiresphere.job.jd;

public enum JdLevel {
    INTERN("Intern"),
    JUNIOR("Junior"),
    MID("Mid-level"),
    SENIOR("Senior"),
    LEAD("Lead");

    private final String label;

    JdLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}