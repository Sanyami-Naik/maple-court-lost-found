package com.community.lostfound;

import com.community.lostfound.dto.ApproveMatchRequest;
import com.community.lostfound.entity.*;
import com.community.lostfound.repository.*;
import com.community.lostfound.service.MatchService;
import com.community.lostfound.webhook.PickupReadyEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MatchServiceTest {
    private final LostReportRepository reports = mock(LostReportRepository.class);
    private final FoundItemRepository items = mock(FoundItemRepository.class);
    private final ApprovedMatchRepository matches = mock(ApprovedMatchRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final MatchService service = new MatchService(reports, items, matches, events);
    private final LocalDate date = LocalDate.of(2026, 1, 31);
    private final ApproveMatchRequest approval = new ApproveMatchRequest(2L, true);

    private FoundItem setup(String lost, String found) {
        var report = new LostReport(lost, " Lobby ", date, "detail", new AppUser("Test", "test@example.invalid", "unused", AppUser.Role.RESIDENT));
        var item = new FoundItem(found, "Lobby", date.plusDays(7), "description");
        ReflectionTestUtils.setField(report, "id", 1L);
        ReflectionTestUtils.setField(item, "id", 2L);
        when(reports.findById(1L)).thenReturn(Optional.of(report));
        when(reports.findForUpdateById(1L)).thenReturn(Optional.of(report));
        when(items.findForUpdateById(2L)).thenReturn(Optional.of(item));
        return item;
    }

    private void candidates(String category, FoundItem... results) {
        when(items.findMatchCandidates(null, FoundItem.Status.AVAILABLE, category,
                "Lobby", date, date.plusDays(7))).thenReturn(List.of(results));
    }

    @Test
    void exactWinsEvenWhenFallbackIsRequestedDirectly() {
        var other = setup("Keys", "Other");
        candidates("Keys", new FoundItem(" Keys ", "Lobby", date, "tag"));
        candidates("Other", other);
        var suggestions = service.suggestMatches(1L).matches();
        assertEquals(1, suggestions.size());
        assertEquals("Exact category: Keys", suggestions.getFirst().reasons().getFirst());
        assertConflict();
    }

    @Test
    void suggestsAndApprovesOnlyFoundOtherAsFallback() {
        var item = setup("Keys", "Other");
        candidates("Other", item);
        var suggestions = service.suggestMatches(1L).matches();
        assertEquals(1, suggestions.size());
        assertEquals("Other fallback: manual category verification required",
                suggestions.getFirst().reasons().getFirst());
        when(matches.saveAndFlush(any(ApprovedMatch.class))).thenAnswer(call -> call.getArgument(0));
        service.approveMatch(1L, approval);
        assertEquals(FoundItem.Status.RESERVED, item.getStatus());
    }

    @ParameterizedTest
    @CsvSource({"Keys,Wallet", "oThEr,Wallet"})
    void unrelatedCategoriesCannotMatch(String lost, String found) {
        var wallet = setup(lost, found);
        candidates(null, wallet);
        candidates("Wallet", wallet);
        assertTrue(service.suggestMatches(1L).matches().isEmpty());
        assertConflict();
    }

    @Test
    void reservedItemCannotBeApprovedEvenWithStaleSuggestion() {
        var item = setup("Keys", "Other");
        candidates("Other", item);
        assertEquals(1, service.suggestMatches(1L).matches().size());
        item.reserve();
        assertConflict();
    }

    @ParameterizedTest
    @CsvSource({"Keys,keys", "Other,OTHER"})
    void returnsAllExactMatchesAndApprovesVerifiedSelection(String lost, String found) {
        var last = setup(lost, found);
        var first = new FoundItem(found, "Lobby", date, "unrelated description");
        candidates(lost, first, last);
        var suggestions = service.suggestMatches(1L).matches();
        assertEquals(List.of(date, date.plusDays(7)), suggestions.stream().map(s -> s.foundDate()).toList());
        assertTrue(suggestions.stream().allMatch(s -> s.reasons().contains("Exact category: " + found)));
        when(items.findMatchCandidates(2L, FoundItem.Status.AVAILABLE, lost,
                "Lobby", date, date.plusDays(7))).thenReturn(List.of(last));
        when(matches.saveAndFlush(any(ApprovedMatch.class))).thenAnswer(call -> call.getArgument(0));
        service.approveMatch(1L, approval);
        assertEquals(FoundItem.Status.RESERVED, last.getStatus());
        verify(events).publishEvent(any(PickupReadyEvent.class));
    }

    @Test
    void approvalRequiresVerification() {
        var error = assertThrows(ResponseStatusException.class,
                () -> service.approveMatch(1L, new ApproveMatchRequest(2L, false)));
        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(reports, items, matches, events);
    }

    @ParameterizedTest
    @EnumSource(value = FoundItem.Status.class, names = {"RESERVED", "COLLECTED"})
    void unavailableItemsCannotBeApproved(FoundItem.Status status) {
        var item = setup("Keys", "Other");
        candidates("Other", item);
        item.reserve();
        if (status == FoundItem.Status.COLLECTED) {
            item.markCollected();
        }
        assertConflict();
    }

    private void assertConflict() {
        var error = assertThrows(ResponseStatusException.class, () -> service.approveMatch(1L, approval));
        assertEquals(409, error.getStatusCode().value());
        verifyNoInteractions(matches, events);
    }
}

