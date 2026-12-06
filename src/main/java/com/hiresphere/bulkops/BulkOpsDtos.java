package com.hiresphere.bulkops;

import com.hiresphere.application.entity.ApplicationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class BulkOpsDtos {

    private BulkOpsDtos() {}

    public record SaveTemplateRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 200) String subject,
            @NotBlank @Size(max = 4000) String body,
            @Size(max = 40) String category
    ) {}

    public record TemplateItem(
            Long id,
            String name,
            String subject,
            String body,
            String category,
            Instant updatedAt
    ) {
        public static TemplateItem from(CompanyEmailTemplate t) {
            return new TemplateItem(
                    t.getId(), t.getName(), t.getSubject(),
                    t.getBody(), t.getCategory(), t.getUpdatedAt()
            );
        }
    }

    public record TemplateListResponse(List<TemplateItem> templates) {}

    public record BulkStageRequest(
            @NotEmpty @Size(max = 50) List<Long> applicationIds,
            @NotNull ApplicationStatus targetStatus,
            @Size(max = 500) String note
    ) {}

    public record BulkStageResponse(int updatedCount, int skippedCount) {}

    public record BulkEmailRequest(
            @NotEmpty @Size(max = 50) List<Long> applicationIds,
            @NotBlank @Size(max = 200) String subject,
            @NotBlank @Size(max = 4000) String body
    ) {}

    public record BulkEmailResponse(int sentCount, int skippedCount) {}
}