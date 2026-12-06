package com.hiresphere.jobalert;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class JobAlertDtos {

    private JobAlertDtos() {}

    public record CreateJobAlertRequest(
            @NotBlank @Size(max = 100) String alertName,
            @Size(max = 200) String keywords,
            @Size(max = 100) String location,
            @Size(max = 20) String workMode,
            BigDecimal minSalaryAnnual,
            Boolean emailEnabled
    ) {}

    public record JobAlertItem(
            Long id,
            String alertName,
            String keywords,
            String location,
            String workMode,
            BigDecimal minSalaryAnnual,
            boolean emailEnabled,
            boolean active,
            int matchCount,
            Instant lastMatchedAt,
            Instant createdAt
    ) {
        public static JobAlertItem from(JobAlert a) {
            return new JobAlertItem(
                    a.getId(),
                    a.getAlertName(),
                    a.getKeywords(),
                    a.getLocation(),
                    a.getWorkMode(),
                    a.getMinSalaryAnnual(),
                    a.isEmailEnabled(),
                    a.isActive(),
                    a.getMatchCount(),
                    a.getLastMatchedAt(),
                    a.getCreatedAt()
            );
        }
    }

    public record JobAlertListResponse(List<JobAlertItem> alerts) {}
}