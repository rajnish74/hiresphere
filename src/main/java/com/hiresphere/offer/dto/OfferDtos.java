package com.hiresphere.offer.dto;

import com.hiresphere.offer.entity.JobOffer;
import com.hiresphere.offer.entity.OfferStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public final class OfferDtos {

    private OfferDtos() {}

    public record SendOfferRequest(
            @NotBlank @Size(max = 80) String offeredCtc,
            @NotNull LocalDate joiningDate,
            @NotBlank @Size(max = 120) String workLocation,
            @NotBlank @Size(max = 40) String employmentType,
            @NotNull LocalDate expiresAt,
            @Size(max = 2500) String termsNotes
    ) {}

    public record AcceptOfferRequest(
            @NotBlank @Size(max = 120) String signedName
    ) {}

    public record DeclineOfferRequest(
            @Size(max = 500) String reason
    ) {}

    public record OfferResponse(
            Long id,
            Long applicationId,
            String jobTitle,
            String companyName,
            String candidateName,
            String offeredCtc,
            LocalDate joiningDate,
            String workLocation,
            String employmentType,
            LocalDate expiresAt,
            String termsNotes,
            OfferStatus status,
            boolean expired,
            String signedName,
            Instant respondedAt,
            String declineReason,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static OfferResponse from(JobOffer o) {
            boolean isExpired = o.getStatus() == OfferStatus.SENT
                    && LocalDate.now().isAfter(o.getExpiresAt());
            return new OfferResponse(
                    o.getId(),
                    o.getApplicationId(),
                    o.getJobTitle(),
                    o.getCompanyName(),
                    o.getCandidateName(),
                    o.getOfferedCtc(),
                    o.getJoiningDate(),
                    o.getWorkLocation(),
                    o.getEmploymentType(),
                    o.getExpiresAt(),
                    o.getTermsNotes(),
                    o.getStatus(),
                    isExpired,
                    o.getSignedName(),
                    o.getRespondedAt(),
                    o.getDeclineReason(),
                    o.getCreatedAt(),
                    o.getUpdatedAt()
            );
        }
    }
}