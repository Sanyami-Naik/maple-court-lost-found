package com.community.lostfound.dto;

import com.community.lostfound.entity.ApprovedMatch;
import com.community.lostfound.entity.FoundItem;
import com.community.lostfound.entity.LostReport;

import java.time.Instant;

public record ApprovedMatchResponse(
        Long matchId,
        Long lostReportId,
        Long foundItemId,
        Instant approvedAt,
        LostReport.Status lostReportStatus,
        FoundItem.Status foundItemStatus
) {
    public static ApprovedMatchResponse from(ApprovedMatch match) {
        LostReport report = match.getLostReport();
        FoundItem item = match.getFoundItem();
        return new ApprovedMatchResponse(match.getId(), report.getId(), item.getId(),
                match.getApprovedAt(), report.getStatus(), item.getStatus());
    }
}
