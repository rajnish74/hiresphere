package com.hiresphere.summary;

import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Recruiter AI", description = "AI help for reading applications")
@RestController
@RequestMapping("/api/v1/recruiter/applications")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class ApplicantSummaryController {

    private final ApplicantSummaryService service;

    @Operation(summary = "A short, neutral summary of an application",
            description = "Describes what the profile and the cover letter say. It never scores, ranks or recommends. "
                    + "The AI is used only if the candidate allowed it and wrote a cover letter; otherwise you get a "
                    + "summary built by our own code from the same facts you already see. Costs AI quota, so it runs only "
                    + "when you ask")
    @PostMapping("/{applicationId}/ai-summary")
    public ApiResponse<ApplicantSummaryResponse> summarise(@AuthenticationPrincipal Jwt jwt,
                                                           @PathVariable Long applicationId) {
        return ApiResponse.ok(service.summarise(Long.valueOf(jwt.getSubject()), applicationId));
    }
}