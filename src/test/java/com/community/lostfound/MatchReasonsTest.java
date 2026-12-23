package com.community.lostfound;

import com.community.lostfound.dto.MatchSuggestionsResponse.Candidate;
import com.community.lostfound.entity.FoundItem;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MatchReasonsTest {
    @Test
    void explainsEachCandidateUsingCalendarDaysAcrossMonthBoundaries() {
        LocalDate lost = LocalDate.of(2026, 1, 31);
        checkReasons(lost, 0, "Found the same day");
        checkReasons(lost, 1, "Found 1 day later");
        checkReasons(lost, 7, "Found 7 days later");
    }

    private void checkReasons(LocalDate lost, int days, String timing) {
        var item = new FoundItem(" Keys ", "Lobby", lost.plusDays(days), "Blue tag");
        var candidate = Candidate.from(item, lost);
        assertEquals(List.of("Exact category: Keys", "Same location: Lobby",
                timing, "Available to reserve"), candidate.reasons());
        assertEquals(item.getCategory(), candidate.category());
        assertEquals(item.getStatus(), candidate.status());
    }
}
