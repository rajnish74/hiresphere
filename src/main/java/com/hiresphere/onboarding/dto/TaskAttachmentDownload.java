package com.hiresphere.onboarding.dto;

import org.springframework.core.io.Resource;

public record TaskAttachmentDownload(Resource resource, String fileName, String contentType) {
}