package com.hiresphere.compliance;

import com.hiresphere.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ComplianceController {

    private final SpamGuardService spamGuardService;
    private final GdprDataExportService dataExportService;

    @GetMapping("/admin/compliance/spam-guard")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<SpamGuardService.SpamGuardReport> spamGuard() {
        return ApiResponse.ok("Spam guard report generated", spamGuardService.scan());
    }

    @GetMapping("/users/me/export-data")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> exportMyData(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        byte[] json = dataExportService.exportMyDataJson(userId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"hiresphere-my-data.json\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(json);
    }
}