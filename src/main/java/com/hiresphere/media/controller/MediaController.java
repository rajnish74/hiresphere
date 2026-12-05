package com.hiresphere.media.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.media.service.MediaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@Tag(name = "Media Assets", description = "Persistent user profile photos and company logos")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class MediaController {

    public record MediaUrlResponse(String url) {
    }

    private final MediaService mediaService;

    @Operation(summary = "Upload or replace current user's profile photo (PNG/JPEG/WebP, max 2 MB)")
    @PreAuthorize("isAuthenticated()")
    @PostMapping(value = "/media/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<MediaUrlResponse> uploadAvatar(@AuthenticationPrincipal Jwt jwt,
                                                      @RequestPart("file") MultipartFile file) {
        String url = mediaService.uploadUserAvatar(Long.valueOf(jwt.getSubject()), file);
        return ApiResponse.ok("Profile photo updated", new MediaUrlResponse(url));
    }

    @Operation(summary = "Delete current user's profile photo")
    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/media/avatar")
    public ApiResponse<Void> deleteAvatar(@AuthenticationPrincipal Jwt jwt) {
        mediaService.deleteUserAvatar(Long.valueOf(jwt.getSubject()));
        return ApiResponse.ok("Profile photo removed", null);
    }

    @Operation(summary = "Upload or replace recruiter's company logo (PNG/JPEG/WebP, max 2 MB)")
    @PreAuthorize("hasRole('RECRUITER')")
    @PostMapping(value = "/media/company-logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<MediaUrlResponse> uploadCompanyLogo(@AuthenticationPrincipal Jwt jwt,
                                                           @RequestPart("file") MultipartFile file) {
        String url = mediaService.uploadCompanyLogo(Long.valueOf(jwt.getSubject()), file);
        return ApiResponse.ok("Company logo updated", new MediaUrlResponse(url));
    }

    @Operation(summary = "Serve user profile photo")
    @GetMapping("/public/media/avatar/{userId}")
    public ResponseEntity<Resource> getAvatar(@PathVariable Long userId) {
        return serve(MediaService.TYPE_USER_AVATAR, userId);
    }

    @Operation(summary = "Serve company logo")
    @GetMapping("/public/media/company-logo/{companyId}")
    public ResponseEntity<Resource> getCompanyLogo(@PathVariable Long companyId) {
        return serve(MediaService.TYPE_COMPANY_LOGO, companyId);
    }

    private ResponseEntity<Resource> serve(String type, Long id) {
        return mediaService.load(type, id)
                .map(media -> ResponseEntity.ok()
                        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                        .contentType(MediaType.parseMediaType(media.contentType()))
                        .body(media.resource()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}