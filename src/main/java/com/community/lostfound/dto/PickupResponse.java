package com.community.lostfound.dto;

import com.community.lostfound.entity.FoundItem;
import com.community.lostfound.entity.LostReport;

import java.time.Instant;

public record PickupResponse(
        Long matchId,
        Long lostReportId,
        Long foundItemId,
        Instant collectedAt,
        LostReport.Status lostReportStatus,
        FoundItem.Status foundItemStatus
) {
}
