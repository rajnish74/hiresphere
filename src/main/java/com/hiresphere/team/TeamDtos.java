package com.hiresphere.team;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public final class TeamDtos {

    private TeamDtos() {}

    public record InviteMemberRequest(
            @NotBlank @Email String email,
            @NotNull CompanyMemberRole role
    ) {}

    public record UpdateRoleRequest(
            @NotNull CompanyMemberRole role
    ) {}

    public record AcceptInviteRequest(
            @NotBlank String token
    ) {}

    public record TeamMemberItem(
            Long id,
            String email,
            String fullName,
            CompanyMemberRole role,
            String status,
            Instant createdAt,
            Instant acceptedAt
    ) {}

    public record TeamSummaryResponse(
            Long companyId,
            String companyName,
            CompanyMemberRole myRole,
            List<TeamMemberItem> members
    ) {}
}