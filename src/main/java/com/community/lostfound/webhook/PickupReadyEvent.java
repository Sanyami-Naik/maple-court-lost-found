package com.community.lostfound.webhook;

import com.community.lostfound.entity.LostReport;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

public record PickupReadyEvent(
        Long matchId,
        Long lostReportId,
        LostReport.Status status,
        Instant timestamp,
        String residentEmail,
        String residentName,
        String itemCategory
) {
    public PickupReadyEvent {
        if (residentName == null || residentName.isBlank()) {
            residentName = "Resident";
        }
    }

    @JsonProperty("eventType")
    public String eventType() {
        return "PICKUP_READY";
    }

    @JsonProperty("recipientEmails")
    public List<String> recipientEmails() {
        return residentEmail == null || residentEmail.isBlank() ? List.of() : List.of(residentEmail);
    }

    @Override
    public String toString() {
        return "PickupReadyEvent[matchId=" + matchId + ", lostReportId=" + lostReportId + "]";
    }
}
