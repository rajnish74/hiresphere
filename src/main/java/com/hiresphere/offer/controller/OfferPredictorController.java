package com.hiresphere.offer.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.offer.dto.OfferPredictionRequest;
import com.hiresphere.offer.dto.OfferPredictionResponse;
import com.hiresphere.offer.service.OfferAcceptancePredictorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Offer Acceptance Predictor", description = "Hybrid deterministic + AI offer acceptance scoring & what-if simulator")
@RestController
@RequestMapping("/api/v1/recruiter/applications")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class OfferPredictorController {

    private final OfferAcceptancePredictorService predictorService;

    @Operation(summary = "Predict offer acceptance probability and simulate what-if offer terms")
    @PostMapping("/{applicationId}/offer-prediction")
    public ApiResponse<OfferPredictionResponse> predictOfferAcceptance(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @RequestBody(required = false) OfferPredictionRequest request
    ) {
        Long recruiterId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok(predictorService.predict(recruiterId, applicationId, request));
    }
}