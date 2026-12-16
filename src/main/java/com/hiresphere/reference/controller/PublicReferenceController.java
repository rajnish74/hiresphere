package com.hiresphere.reference.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.reference.dto.PublicReferenceFormDto;
import com.hiresphere.reference.dto.SubmitReferenceResponseRequest;
import com.hiresphere.reference.service.ReferenceCheckService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Public Reference Check Form", description = "Passwordless one-time referee feedback submission")
@RestController
@RequestMapping("/api/v1/public/references")
@RequiredArgsConstructor
public class PublicReferenceController {

    private final ReferenceCheckService referenceService;

    @Operation(summary = "Load public reference check form metadata by secure token")
    @GetMapping("/{token}")
    public ApiResponse<PublicReferenceFormDto> getForm(@PathVariable String token) {
        return ApiResponse.ok(referenceService.getPublicForm(token));
    }

    @Operation(summary = "Submit structured reference feedback (locks token as single-use)")
    @PostMapping("/{token}")
    public ApiResponse<PublicReferenceFormDto> submitForm(
            @PathVariable String token,
            @Valid @RequestBody SubmitReferenceResponseRequest request
    ) {
        return ApiResponse.ok("Reference submitted — thank you!", referenceService.submitPublicForm(token, request));
    }
}