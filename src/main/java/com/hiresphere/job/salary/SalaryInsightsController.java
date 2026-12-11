package com.hiresphere.job.salary;

import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Salary Insights", description = "Real-time market compensation percentiles from published jobs")
@RestController
@RequestMapping("/api/v1/public/salary-insights")
@RequiredArgsConstructor
public class SalaryInsightsController {

    private final SalaryInsightsService service;

    @Operation(summary = "Get P25/Median/P75 salary percentiles and breakdowns")
    @GetMapping
    public ApiResponse<SalaryInsightsService.SalaryInsightsResponse> getInsights(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String workMode,
            @RequestParam(required = false) Integer minExp,
            @RequestParam(required = false) Integer maxExp
    ) {
        return ApiResponse.ok(service.getInsights(q, location, workMode, minExp, maxExp));
    }
}