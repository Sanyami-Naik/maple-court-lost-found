package com.community.lostfound.dto;

import com.community.lostfound.entity.FoundItem;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

public record MatchSuggestionsResponse(
        Long lostReportId,
        String privateDetail,
        List<Candidate> matches
) {
    public record Candidate(
            Long id,
            String category,
            String location,
            LocalDate foundDate,
            String description,
            FoundItem.Status status,
            List<String> reasons
    ) {
        public static Candidate from(FoundItem item, LocalDate lostDate) {
            return from(item, lostDate, false);
        }

        public static Candidate from(FoundItem item, LocalDate lostDate, boolean fallback) {
            long days = ChronoUnit.DAYS.between(lostDate, item.getFoundDate());
            String timing = days == 0 ? "Found the same day"
                    : "Found " + days + (days == 1 ? " day later" : " days later");

            List<String> reasons = List.of(
                    fallback ? "Other fallback: manual category verification required"
                            : "Exact category: " + item.getCategory().strip(),
                    "Same location: " + item.getLocation().strip(),
                    timing,
                    "Available to reserve"
            );
            return new Candidate(item.getId(), item.getCategory(), item.getLocation(),
                    item.getFoundDate(), item.getDescription(), item.getStatus(), reasons);
        }
    }
}
