package com.hiresphere.reference.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.reference.dto.CreateReferenceRequest;
import com.hiresphere.reference.dto.ReferenceCheckDto;
import com.hiresphere.reference.service.ReferenceCheckService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Recruiter Reference Checks", description = "Automated reference check requests and verified scorecards")
@RestController
@RequestMapping("/api/v1/recruiter/applications")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterReferenceController {

    private final ReferenceCheckService referenceService;

    @Operation(summary = "List reference checks for a candidate application")
    @GetMapping("/{applicationId}/references")
    public ApiResponse<List<ReferenceCheckDto>> listReferences(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId
    ) {
        return ApiResponse.ok(referenceService.listForRecruiter(Long.parseLong(jwt.getSubject()), applicationId));
    }

    @Operation(summary = "Send a secure one-time reference check request to a referee")
    @PostMapping("/{applicationId}/references")
    public ApiResponse<ReferenceCheckDto> createReference(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody CreateReferenceRequest request
    ) {
        return ApiResponse.ok(
                "Reference check request sent",
                referenceService.createRequest(Long.parseLong(jwt.getSubject()), applicationId, request)
        );
    }
}