package com.hiresphere.talentpool;

import com.hiresphere.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/recruiter/talent-pool")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterTalentPoolController {

    private final TalentPoolService service;

    @GetMapping("/{candidateUserId}")
    public ApiResponse<TalentPoolDtos.CandidateTalentPoolResponse> get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long candidateUserId
    ) {
        return ApiResponse.ok("Talent pool loaded",
                service.getForCandidate(Long.parseLong(jwt.getSubject()), candidateUserId));
    }

    @PostMapping("/{candidateUserId}/tags")
    public ApiResponse<TalentPoolDtos.CandidateTalentPoolResponse> addTag(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long candidateUserId,
            @Valid @RequestBody TalentPoolDtos.AddTagRequest request
    ) {
        return ApiResponse.ok("Tag added",
                service.addTag(Long.parseLong(jwt.getSubject()), candidateUserId, request.tagLabel()));
    }

    @DeleteMapping("/{candidateUserId}/tags")
    public ApiResponse<TalentPoolDtos.CandidateTalentPoolResponse> removeTag(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long candidateUserId,
            @RequestParam String tagLabel
    ) {
        return ApiResponse.ok("Tag removed",
                service.removeTag(Long.parseLong(jwt.getSubject()), candidateUserId, tagLabel));
    }

    @PostMapping("/{candidateUserId}/invite")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TalentPoolDtos.InviteItem> invite(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long candidateUserId,
            @Valid @RequestBody TalentPoolDtos.SendInviteRequest request
    ) {
        return ApiResponse.ok("Direct invite sent",
                service.sendInvite(Long.parseLong(jwt.getSubject()), candidateUserId, request));
    }
}