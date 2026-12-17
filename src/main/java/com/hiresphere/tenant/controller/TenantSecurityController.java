package com.hiresphere.tenant.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.tenant.dto.TenantSecurityPostureDto;
import com.hiresphere.tenant.service.TenantSecurityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Tenant Security", description = "Multi-tenant workspace isolation & security posture")
@RestController
@RequestMapping("/api/v1/recruiter/tenant")
@PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
@RequiredArgsConstructor
public class TenantSecurityController {

    private final TenantSecurityService service;

    @Operation(summary = "Get active workspace tenant isolation & security posture")
    @GetMapping("/security-posture")
    public ApiResponse<TenantSecurityPostureDto> getPosture(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(service.getPosture(Long.valueOf(jwt.getSubject())));
    }
}