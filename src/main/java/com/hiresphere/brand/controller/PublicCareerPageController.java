package com.hiresphere.brand.controller;

import com.hiresphere.brand.dto.CareerSlugDto;
import com.hiresphere.brand.dto.PublicCareerPageResponse;
import com.hiresphere.brand.service.CareerPageService;
import com.hiresphere.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/public/careers")
@RequiredArgsConstructor
public class PublicCareerPageController {

    private final CareerPageService careerPageService;

    @GetMapping("/{slug}")
    public ApiResponse<PublicCareerPageResponse> getBySlug(
            @PathVariable String slug,
            @AuthenticationPrincipal Jwt jwt
    ) {
        Long viewerUserId = jwt != null ? Long.parseLong(jwt.getSubject()) : null;
        return ApiResponse.ok("Career page loaded", careerPageService.getPublicBySlug(slug, viewerUserId));
    }

    @GetMapping("/company/{companyId}/slug")
    public ApiResponse<CareerSlugDto> getSlugByCompany(@PathVariable Long companyId) {
        String slug = careerPageService.findPublishedSlugForCompany(companyId);
        return ApiResponse.ok("Career page lookup complete", new CareerSlugDto(slug));
    }
}