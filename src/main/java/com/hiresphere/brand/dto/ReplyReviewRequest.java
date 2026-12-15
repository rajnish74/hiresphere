package com.hiresphere.brand.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReplyReviewRequest(
        @NotBlank @Size(min = 5, max = 1500) String reply
) {
}