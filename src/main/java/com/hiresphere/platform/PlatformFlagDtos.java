package com.hiresphere.platform;

import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class PlatformFlagDtos {

    private PlatformFlagDtos() {}

    public record UpdateFlagRequest(
            Boolean enabled,
            @Size(max = 500) String payloadText
    ) {}

    public record FlagItem(
            String flagKey,
            String label,
            String description,
            boolean enabled,
            String payloadText,
            String updatedBy,
            Instant updatedAt
    ) {
        public static FlagItem from(PlatformFeatureFlag f) {
            return new FlagItem(
                    f.getFlagKey(),
                    f.getLabel(),
                    f.getDescription(),
                    f.isEnabled(),
                    f.getPayloadText(),
                    f.getUpdatedBy(),
                    f.getUpdatedAt()
            );
        }
    }

    public record FlagListResponse(List<FlagItem> flags) {}

    public record PublicPlatformConfig(
            boolean aiMockInterview,
            boolean aiResumeScan,
            boolean aiJdGenerator,
            boolean aiInterviewKit,
            boolean maintenanceBannerEnabled,
            String maintenanceBannerMessage
    ) {}
}