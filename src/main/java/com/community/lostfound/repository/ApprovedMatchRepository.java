package com.community.lostfound.repository;

import com.community.lostfound.entity.ApprovedMatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ApprovedMatchRepository
        extends JpaRepository<ApprovedMatch, Long> {

    Optional<ApprovedMatch> findByLostReportId(Long reportId);
}
