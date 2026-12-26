package com.hiresphere.admin.controller;

import com.hiresphere.admin.service.SystemErrorLogService;
import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin System Error Monitor", description = "14-day TTL-bounded 5xx error ledger paired with Sentry")
@RestController
@RequestMapping("/api/v1/admin/errors")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSystemErrorController {

    private final SystemErrorLogService service;

    public record PurgeResult(int deletedRows) {}

    @Operation(summary = "View recent 5xx server errors and 14-day retention stats")
    @GetMapping
    public ApiResponse<SystemErrorLogService.ErrorMonitorOverview> overview(
            @RequestParam(defaultValue = "50") int limit) {
        return ApiResponse.ok(service.getOverview(limit));
    }

    @Operation(summary = "Run 14-day TTL purge immediately")
    @PostMapping("/purge")
    public ApiResponse<PurgeResult> purgeExpired() {
        int removed = service.purgeExpired();
        return ApiResponse.ok("TTL cleanup completed", new PurgeResult(removed));
    }

    @Operation(summary = "Clear all stored error logs")
    @DeleteMapping
    public ApiResponse<PurgeResult> clearAll() {
        int removed = service.clearAll();
        return ApiResponse.ok("Error logs cleared", new PurgeResult(removed));
    }

    @Operation(summary = "Record a harmless synthetic test error row to verify UI")
    @PostMapping("/test")
    public ApiResponse<Void> recordTest(@AuthenticationPrincipal Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        service.recordSyntheticTest(email != null ? email : "admin");
        return ApiResponse.ok("Synthetic test error logged", null);
    }
}
