package com.community.lostfound.controller;

import com.community.lostfound.dto.CreateLostReportRequest;
import com.community.lostfound.dto.LostReportResponse;
import com.community.lostfound.entity.LostReport;
import com.community.lostfound.service.LostReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/lost-reports")
public class LostReportController {

    private final LostReportService lostReportService;

    public LostReportController(LostReportService lostReportService) {
        this.lostReportService = lostReportService;
    }

    @GetMapping
    public ResponseEntity<List<LostReportResponse>> listLostReports(Authentication authentication) {
        List<LostReportResponse> reports = lostReportService.listLostReports(authentication).stream()
                .map(LostReportResponse::from)
                .toList();
        return ResponseEntity.ok(reports);
    }

    @PostMapping
    public ResponseEntity<LostReportResponse> createLostReport(
            @Valid @RequestBody CreateLostReportRequest request, Authentication authentication) {
        LostReport savedReport = lostReportService.createLostReport(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(LostReportResponse.from(savedReport));
    }
}
