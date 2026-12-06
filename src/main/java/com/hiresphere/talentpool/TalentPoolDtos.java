package com.hiresphere.talentpool;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class TalentPoolDtos {

    private TalentPoolDtos() {}

    public record AddTagRequest(
            @NotBlank @Size(max = 50) String tagLabel
    ) {}

    public record SendInviteRequest(
            @NotNull Long jobId,
            @Size(max = 1000) String message
    ) {}

    public record InviteItem(
            Long id,
            Long jobId,
            String jobTitle,
            String message,
            Instant createdAt
    ) {
        public static InviteItem from(JobReengagementInvite i) {
            return new InviteItem(i.getId(), i.getJobId(), i.getJobTitle(), i.getMessage(), i.getCreatedAt());
        }
    }

    public record CandidateTalentPoolResponse(
            Long candidateUserId,
            List<String> tags,
            List<InviteItem> invites
    ) {}
}