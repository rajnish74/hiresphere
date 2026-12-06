package com.hiresphere.platform;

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
public class PlatformFlagController {

    private final PlatformFlagService flagService;

    @GetMapping("/public/platform-config")
    public ApiResponse<PlatformFlagDtos.PublicPlatformConfig> publicConfig() {
        return ApiResponse.ok("Platform config loaded", flagService.getPublicConfig());
    }

    @GetMapping("/admin/platform-flags")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<PlatformFlagDtos.FlagListResponse> listFlags() {
        return ApiResponse.ok("Feature flags loaded", flagService.listAll());
    }

    @PatchMapping("/admin/platform-flags/{flagKey}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<PlatformFlagDtos.FlagItem> updateFlag(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String flagKey,
            @Valid @RequestBody PlatformFlagDtos.UpdateFlagRequest request
    ) {
        Long adminId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Feature flag updated", flagService.update(adminId, flagKey, request));
    }
}