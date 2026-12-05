package com.hiresphere.admin.dto;

import java.time.LocalDate;
import java.util.List;

public record PlatformTrends(int days, List<DailyPoint> points) {

    public record DailyPoint(LocalDate date, long candidates, long recruiters, long applications) {
    }
}