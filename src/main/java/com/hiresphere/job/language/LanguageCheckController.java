package com.hiresphere.job.language;

import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Recruiter language check", description = "Find wording in a job post that can exclude people")
@RestController
@RequestMapping("/api/v1/recruiter/language-check")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class LanguageCheckController {

    private final LanguageCheckService service;

    public record Request(@NotBlank @Size(max = 10000) String text) {
    }

    @Operation(summary = "Check job text for exclusionary wording",
            description = "Free and instant: no AI, nothing leaves our server. It is a guide, not legal advice, and it "
                    + "only understands English. The returned text is the cleaned text the positions refer to")
    @PostMapping
    public ApiResponse<LanguageCheckResponse> check(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Request request) {
        return ApiResponse.ok(service.check(Long.valueOf(jwt.getSubject()), request.text()));
    }
}