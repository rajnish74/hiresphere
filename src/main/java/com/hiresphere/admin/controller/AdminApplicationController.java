package com.hiresphere.admin.controller;

import com.hiresphere.application.dto.AdminApplicationSummary;
import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.service.JobApplicationService;
import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.dto.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin applications", description = "Platform-wide hiring and placement ledger")
@RestController
@RequestMapping("/api/v1/admin/applications")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminApplicationController {

    private final JobApplicationService applicationService;

    @Operation(summary = "List platform applications and hires",
            description = "Filter by status (e.g. HIRED, OFFER), companyId, or search by candidate/job/company")
    @GetMapping
    public ApiResponse<PageResponse<AdminApplicationSummary>> list(
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(applicationService.listForAdmin(status, companyId, q, page, size));
    }
}