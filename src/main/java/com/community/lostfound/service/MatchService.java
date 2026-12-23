package com.community.lostfound.service;

import com.community.lostfound.dto.ApproveMatchRequest;
import com.community.lostfound.dto.ApprovedMatchResponse;
import com.community.lostfound.dto.MatchSuggestionsResponse.Candidate;
import com.community.lostfound.dto.MatchSuggestionsResponse;
import com.community.lostfound.dto.PickupResponse;
import com.community.lostfound.entity.ApprovedMatch;
import com.community.lostfound.entity.FoundItem;
import com.community.lostfound.entity.LostReport;
import com.community.lostfound.repository.ApprovedMatchRepository;
import com.community.lostfound.repository.FoundItemRepository;
import com.community.lostfound.repository.LostReportRepository;
import com.community.lostfound.webhook.PickupReadyEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

@Service
public class MatchService {
    private static final Logger log = LoggerFactory.getLogger(MatchService.class);

    private final LostReportRepository lostReportRepository;
    private final FoundItemRepository foundItemRepository;
    private final ApprovedMatchRepository approvedMatchRepository;

    private final ApplicationEventPublisher events;

    public MatchService(LostReportRepository lostReportRepository,
                        FoundItemRepository foundItemRepository,
                        ApprovedMatchRepository approvedMatchRepository,
                        ApplicationEventPublisher events) {
        this.lostReportRepository = lostReportRepository;
        this.foundItemRepository = foundItemRepository;
        this.approvedMatchRepository = approvedMatchRepository;
        this.events = events;
    }

    @Transactional(rollbackFor = Exception.class)
    public ApprovedMatchResponse approveMatch(Long reportId, ApproveMatchRequest request) {
        if (!Boolean.TRUE.equals(request.privateDetailVerified())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Private detail verification required");
        }

        LostReport report = lostReportRepository.findForUpdateById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        FoundItem item = foundItemRepository.findForUpdateById(request.foundItemId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (report.getStatus() != LostReport.Status.SUBMITTED
                || item.getStatus() != FoundItem.Status.AVAILABLE
                || !isEligible(report, item)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match is not eligible for approval");
        }

        report.markReadyForPickup();
        item.reserve();
        try {
            ApprovedMatch match = approvedMatchRepository.saveAndFlush(new ApprovedMatch(report, item));
            var resident = report.getResident();
            events.publishEvent(new PickupReadyEvent(
                    match.getId(), report.getId(), report.getStatus(), match.getApprovedAt(),
                    resident == null ? null : resident.getEmail(),
                    resident == null ? null : resident.getName(),
                    report.getCategory()));
            log.info("PickupReadyEvent published, awaiting commit");
            return ApprovedMatchResponse.from(match);
        } catch (DataIntegrityViolationException ex) {
            // PostgreSQL unique violation on the report or item reservation.
            if (ex.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Match already reserved", ex);
            }
            throw ex;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public PickupResponse pickup(Long reportId) {
        LostReport report = lostReportRepository.findForUpdateById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        ApprovedMatch match = approvedMatchRepository.findByLostReportId(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "No approved match"));
        FoundItem item = foundItemRepository.findForUpdateById(match.getFoundItem().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Reserved item missing"));

        if (report.getStatus() != LostReport.Status.READY_FOR_PICKUP
                || item.getStatus() != FoundItem.Status.RESERVED
                || match.getCollectedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match is not eligible for pickup");
        }

        report.markCollected();
        item.markCollected();
        match.markCollected();
        return new PickupResponse(match.getId(), report.getId(), item.getId(),
                match.getCollectedAt(), report.getStatus(), item.getStatus());
    }

    @Transactional(readOnly = true)
    public MatchSuggestionsResponse suggestMatches(Long id) {
        LostReport report = lostReportRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (report.getStatus() != LostReport.Status.SUBMITTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only submitted lost reports can be matched");
        }

        List<FoundItem> items = findCandidates(report);
        List<Candidate> matches = items.stream()
                .map(item -> Candidate.from(item, report.getLostDate(), !sameCategory(report, item)))
                .toList();
        return new MatchSuggestionsResponse(report.getId(), report.getPrivateDetail(), matches);
    }

    private boolean sameCategory(LostReport report, FoundItem item) {
        return report.getCategory().strip().equalsIgnoreCase(item.getCategory().strip());
    }

    private boolean isEligible(LostReport report, FoundItem item) {
        if (sameCategory(report, item)) {
            return !queryCandidates(report, item.getId(), report.getCategory().strip()).isEmpty();
        }
        // A fallback must not bypass an exact match for a different item.
        return findCandidates(report).stream()
                .anyMatch(candidate -> item.getId().equals(candidate.getId()));
    }

    private List<FoundItem> findCandidates(LostReport report) {
        String category = report.getCategory().strip();
        List<FoundItem> exact = queryCandidates(report, null, category);
        if (!exact.isEmpty() || "Other".equalsIgnoreCase(category)) {
            return exact;
        }
        return queryCandidates(report, null, "Other");
    }

    private List<FoundItem> queryCandidates(LostReport report, Long itemId, String category) {
        LocalDate lostDate = report.getLostDate();
        return foundItemRepository.findMatchCandidates(itemId, FoundItem.Status.AVAILABLE,
                category, report.getLocation().strip(), lostDate, lostDate.plusDays(7));
    }
}
