package com.hiresphere.support.dto;

import java.util.List;

public record AdminSupportOverview(
        long openCount,
        long inProgressCount,
        long resolvedCount,
        List<SupportTicketDto> tickets
) {}
