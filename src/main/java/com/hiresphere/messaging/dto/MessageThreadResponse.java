package com.hiresphere.messaging.dto;

import java.util.List;

public record MessageThreadResponse(
        Long applicationId,
        boolean canSend,
        String lockReason,
        List<ApplicationMessageResponse> messages
) {
}