package com.community.lostfound.controller;

import com.community.lostfound.dto.ApproveMatchRequest;
import com.community.lostfound.dto.ApprovedMatchResponse;
import com.community.lostfound.dto.MatchSuggestionsResponse;
import com.community.lostfound.dto.PickupResponse;
import com.community.lostfound.service.MatchService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lost-reports")
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    @PostMapping("/{reportId}/matches/approve")
    public ResponseEntity<ApprovedMatchResponse> approveMatch(
            @PathVariable("reportId") Long reportId,
            @Valid @RequestBody ApproveMatchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(matchService.approveMatch(reportId, request));
    }

    @PostMapping("/{reportId}/pickup")
    public ResponseEntity<PickupResponse> pickup(@PathVariable("reportId") Long reportId) {
        return ResponseEntity.ok(matchService.pickup(reportId));
    }

    @GetMapping("/{id}/matches")
    public ResponseEntity<MatchSuggestionsResponse> suggestMatches(@PathVariable("id") Long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(matchService.suggestMatches(id));
    }
}
