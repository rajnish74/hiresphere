package com.hiresphere.worksample.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record WorkSampleDraftDto(
        String title,
        String brief,
        String techStack
) {}