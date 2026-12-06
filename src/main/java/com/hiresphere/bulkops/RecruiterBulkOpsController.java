package com.hiresphere.bulkops;

import com.hiresphere.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/recruiter/bulk")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterBulkOpsController {

    private final BulkOpsService bulkOpsService;

    @GetMapping("/templates")
    public ApiResponse<BulkOpsDtos.TemplateListResponse> listTemplates(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok("Templates loaded", bulkOpsService.listTemplates(Long.parseLong(jwt.getSubject())));
    }

    @PostMapping("/templates")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BulkOpsDtos.TemplateItem> createTemplate(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BulkOpsDtos.SaveTemplateRequest request
    ) {
        return ApiResponse.ok("Template saved", bulkOpsService.createTemplate(Long.parseLong(jwt.getSubject()), request));
    }

    @DeleteMapping("/templates/{templateId}")
    public ApiResponse<String> deleteTemplate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long templateId
    ) {
        bulkOpsService.deleteTemplate(Long.parseLong(jwt.getSubject()), templateId);
        return ApiResponse.ok("Template deleted", "OK");
    }

    @PostMapping("/move-stage")
    public ApiResponse<BulkOpsDtos.BulkStageResponse> bulkMoveStage(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BulkOpsDtos.BulkStageRequest request
    ) {
        return ApiResponse.ok("Bulk stage update complete",
                bulkOpsService.bulkMoveStage(Long.parseLong(jwt.getSubject()), request));
    }

    @PostMapping("/send-email")
    public ApiResponse<BulkOpsDtos.BulkEmailResponse> bulkSendEmail(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BulkOpsDtos.BulkEmailRequest request
    ) {
        return ApiResponse.ok("Bulk emails sent",
                bulkOpsService.bulkSendEmail(Long.parseLong(jwt.getSubject()), request));
    }
}