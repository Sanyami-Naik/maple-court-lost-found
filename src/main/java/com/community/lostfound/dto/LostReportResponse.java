package com.community.lostfound.dto;

import com.community.lostfound.entity.LostReport;

import java.time.LocalDate;

public record LostReportResponse(
        Long id,
        String category,
        String location,
        LocalDate lostDate,
        LostReport.Status status
) {
    public static LostReportResponse from(LostReport report) {
        return new LostReportResponse(
                report.getId(),
                report.getCategory(),
                report.getLocation(),
                report.getLostDate(),
                report.getStatus()
        );
    }
}
