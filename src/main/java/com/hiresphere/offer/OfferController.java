package com.hiresphere.offer;

import com.hiresphere.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OfferController {

    private final OfferService offerService;

    @GetMapping("/recruiter/applications/{applicationId}/offer")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<OfferDtos.OfferResponse> getRecruiterOffer(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Offer details loaded", offerService.getForRecruiter(userId, applicationId));
    }

    @PostMapping("/recruiter/applications/{applicationId}/offer")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<OfferDtos.OfferResponse> sendOffer(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody OfferDtos.SendOfferRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Offer sent to candidate", offerService.sendOrRevise(userId, applicationId, request));
    }

    @PostMapping("/recruiter/applications/{applicationId}/offer/revoke")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<OfferDtos.OfferResponse> revokeOffer(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Offer revoked", offerService.revoke(userId, applicationId));
    }

    @GetMapping("/candidate/applications/{applicationId}/offer")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<OfferDtos.OfferResponse> getCandidateOffer(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Offer details loaded", offerService.getForCandidate(userId, applicationId));
    }

    @PostMapping("/candidate/applications/{applicationId}/offer/accept")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<OfferDtos.OfferResponse> acceptOffer(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody OfferDtos.AcceptOfferRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Offer accepted", offerService.accept(userId, applicationId, request.signedName()));
    }

    @PostMapping("/candidate/applications/{applicationId}/offer/decline")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<OfferDtos.OfferResponse> declineOffer(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @RequestBody(required = false) OfferDtos.DeclineOfferRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        String reason = request != null ? request.reason() : null;
        return ApiResponse.ok("Offer declined", offerService.decline(userId, applicationId, reason));
    }
}