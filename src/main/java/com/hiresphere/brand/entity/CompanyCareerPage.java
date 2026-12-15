package com.hiresphere.brand.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "company_career_pages")
@Getter
@NoArgsConstructor
public class CompanyCareerPage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false, unique = true)
    private Long companyId;

    @Column(nullable = false, unique = true, length = 90)
    private String slug;

    @Column(length = 220)
    private String tagline;

    @Column(name = "accent_color", nullable = false, length = 24)
    private String accentColor = "indigo";

    @Column(name = "culture_summary", columnDefinition = "TEXT")
    private String cultureSummary;

    @Column(name = "perks_json", nullable = false, columnDefinition = "TEXT")
    private String perksJson = "[]";

    @Column(name = "tech_stack_json", nullable = false, columnDefinition = "TEXT")
    private String techStackJson = "[]";

    @Column(name = "hiring_steps_json", nullable = false, columnDefinition = "TEXT")
    private String hiringStepsJson = "[]";

    @Column(nullable = false)
    private boolean published;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public CompanyCareerPage(Long companyId,
                             String slug,
                             String tagline,
                             String accentColor,
                             String cultureSummary,
                             String perksJson,
                             String techStackJson,
                             String hiringStepsJson,
                             boolean published) {
        this.companyId = companyId;
        this.slug = slug;
        this.tagline = tagline;
        this.accentColor = accentColor;
        this.cultureSummary = cultureSummary;
        this.perksJson = perksJson;
        this.techStackJson = techStackJson;
        this.hiringStepsJson = hiringStepsJson;
        this.published = published;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(String slug,
                       String tagline,
                       String accentColor,
                       String cultureSummary,
                       String perksJson,
                       String techStackJson,
                       String hiringStepsJson,
                       boolean published) {
        this.slug = slug;
        this.tagline = tagline;
        this.accentColor = accentColor;
        this.cultureSummary = cultureSummary;
        this.perksJson = perksJson;
        this.techStackJson = techStackJson;
        this.hiringStepsJson = hiringStepsJson;
        this.published = published;
        this.updatedAt = Instant.now();
    }
}