package com.hiresphere.job.jd;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.job.entity.WorkMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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

import java.util.List;

@Tag(name = "Recruiter AI", description = "AI help for writing job posts")
@RestController
@RequestMapping("/api/v1/recruiter/ai")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class JobDescriptionController {

    private final JobDescriptionService service;

    public record Request(
            @NotBlank @Size(max = 100) String title,
            JdLevel level,
            @Size(max = 15) List<@NotBlank @Size(max = 60) String> skills,
            @Min(0) @Max(40) Integer minExperienceYears,
            WorkMode workMode,
            @Size(max = 100) String location,
            @Size(max = 8) List<@NotBlank @Size(max = 200) String> highlights) {
    }

    @Operation(summary = "Draft a job description from a short brief",
            description = "The AI only sees the title, level, skills, years, city and the points you write. It never "
                    + "sees any candidate data. The result is a draft: read and edit it before you publish. It is "
                    + "checked for invented numbers, pay, skills and exclusionary wording, and you get a fixed outline "
                    + "built only from your own points when the AI is not available")
    @PostMapping("/job-description")
    public ApiResponse<JobDescriptionResponse> generate(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Request request) {
        JdBrief brief = new JdBrief(request.title(), request.level(), request.skills(), request.minExperienceYears(),
                request.workMode(), request.location(), request.highlights());
        return ApiResponse.ok(service.generate(Long.valueOf(jwt.getSubject()), brief));
    }
}