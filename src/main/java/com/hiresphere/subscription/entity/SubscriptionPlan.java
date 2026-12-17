package com.hiresphere.subscription.entity;

import java.util.List;

public enum SubscriptionPlan {
    FREE(
            "Starter Free",
            "Ideal for small teams trying HireSphere.",
            0,
            0,
            3,
            2,
            100,
            List.of("Up to 3 active job posts", "Standard ATS Kanban pipeline", "100 AI credits / month", "2 workspace seats")
    ),
    PRO(
            "Pro Growth",
            "Full AI recruiting, outreach & brand suite for scaling teams.",
            4999,
            3999,
            25,
            10,
            1500,
            List.of("Up to 25 active job posts", "Automated outreach sequences", "Offer Predictor & Reference Checks", "Work-Sample & Behavioral Assessments", "1,500 AI credits / month")
    ),
    ENTERPRISE(
            "Enterprise",
            "High-volume hiring with priority limits & dedicated governance.",
            14999,
            11999,
            250,
            50,
            10000,
            List.of("Up to 250 active job posts", "50 workspace seats & RBAC", "Strict tenant isolation & audit logs", "10,000 AI credits / month", "Signed webhooks & custom career page")
    );

    private final String displayName;
    private final String tagline;
    private final int monthlyPriceInr;
    private final int yearlyMonthlyPriceInr;
    private final int maxActiveJobs;
    private final int maxTeamSeats;
    private final int maxMonthlyAiCredits;
    private final List<String> features;

    SubscriptionPlan(String displayName, String tagline, int monthlyPriceInr, int yearlyMonthlyPriceInr,
                     int maxActiveJobs, int maxTeamSeats, int maxMonthlyAiCredits, List<String> features) {
        this.displayName = displayName;
        this.tagline = tagline;
        this.monthlyPriceInr = monthlyPriceInr;
        this.yearlyMonthlyPriceInr = yearlyMonthlyPriceInr;
        this.maxActiveJobs = maxActiveJobs;
        this.maxTeamSeats = maxTeamSeats;
        this.maxMonthlyAiCredits = maxMonthlyAiCredits;
        this.features = features;
    }

    public String displayName() { return displayName; }
    public String tagline() { return tagline; }
    public int monthlyPriceInr() { return monthlyPriceInr; }
    public int yearlyMonthlyPriceInr() { return yearlyMonthlyPriceInr; }
    public int maxActiveJobs() { return maxActiveJobs; }
    public int maxTeamSeats() { return maxTeamSeats; }
    public int maxMonthlyAiCredits() { return maxMonthlyAiCredits; }
    public List<String> features() { return features; }

    public int priceFor(String cycle) {
        return "YEARLY".equalsIgnoreCase(cycle) ? yearlyMonthlyPriceInr * 12 : monthlyPriceInr;
    }
}