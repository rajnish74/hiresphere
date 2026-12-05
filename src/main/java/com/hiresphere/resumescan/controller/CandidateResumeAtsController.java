package com.hiresphere.resumescan.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.resumescan.dto.ResumeAtsScanResponse;
import com.hiresphere.resumescan.service.ResumeAtsScanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Candidate Resume ATS Scanner", description = "Scan profile or uploaded PDF resumes for ATS score and AI review")
@RestController
@RequestMapping("/api/v1/candidates/me/resume-ats")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateResumeAtsController {

    private final ResumeAtsScanService scanService;

    @Operation(summary = "Scan candidate's saved profile PDF resume")
    @PostMapping("/scan-profile")
    public ApiResponse<ResumeAtsScanResponse> scanProfile(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long targetJobId,
            @RequestParam(defaultValue = "false") boolean consent) {
        return ApiResponse.ok(scanService.scanProfileResume(Long.valueOf(jwt.getSubject()), targetJobId, consent));
    }

    @Operation(summary = "Upload and scan any PDF resume for ATS score & AI critique")
    @PostMapping(value = "/scan-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ResumeAtsScanResponse> scanUpload(
            @AuthenticationPrincipal Jwt jwt,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) Long targetJobId,
            @RequestParam(defaultValue = "false") boolean consent) {
        return ApiResponse.ok(scanService.scanUploadedPdf(Long.valueOf(jwt.getSubject()), file, targetJobId, consent));
    }
}