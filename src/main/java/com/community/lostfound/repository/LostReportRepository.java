package com.community.lostfound.repository;

import com.community.lostfound.entity.AppUser;
import com.community.lostfound.entity.LostReport;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface LostReportRepository
        extends JpaRepository<LostReport, Long> {

    List<LostReport> findByResidentOrderByIdDesc(AppUser resident);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<LostReport> findForUpdateById(Long id);
}
