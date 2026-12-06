package com.hiresphere.team;

import com.hiresphere.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/recruiter/team")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class CompanyTeamController {

    private final CompanyTeamService teamService;

    @GetMapping
    public ApiResponse<TeamDtos.TeamSummaryResponse> getTeam(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok("Team loaded", teamService.getTeam(Long.parseLong(jwt.getSubject())));
    }

    @PostMapping("/invite")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TeamDtos.TeamMemberItem> invite(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TeamDtos.InviteMemberRequest request
    ) {
        return ApiResponse.ok("Team invitation sent",
                teamService.inviteMember(Long.parseLong(jwt.getSubject()), request));
    }

    @PostMapping("/accept-invite")
    public ApiResponse<TeamDtos.TeamSummaryResponse> acceptInvite(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TeamDtos.AcceptInviteRequest request
    ) {
        return ApiResponse.ok("Joined company workspace",
                teamService.acceptInvite(Long.parseLong(jwt.getSubject()), request.token()));
    }

    @PatchMapping("/{memberId}/role")
    public ApiResponse<TeamDtos.TeamMemberItem> updateRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long memberId,
            @Valid @RequestBody TeamDtos.UpdateRoleRequest request
    ) {
        return ApiResponse.ok("Role updated",
                teamService.updateRole(Long.parseLong(jwt.getSubject()), memberId, request.role()));
    }

    @DeleteMapping("/{memberId}")
    public ApiResponse<String> remove(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long memberId
    ) {
        teamService.removeMember(Long.parseLong(jwt.getSubject()), memberId);
        return ApiResponse.ok("Member removed", "OK");
    }
}