package com.community.lostfound.repository;

import com.community.lostfound.entity.FoundItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FoundItemRepository
        extends JpaRepository<FoundItem, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<FoundItem> findForUpdateById(Long id);

    // PostgreSQL's whitespace class also handles tabs and line breaks.
    @Query("""
            select item from FoundItem item
            where item.status = :status
              and (:itemId is null or item.id = :itemId)
              and lower(cast(function('regexp_replace', item.category,
                      '^[[:space:]]+|[[:space:]]+$', '', 'g') as String)) = lower(:category)
              and lower(cast(function('regexp_replace', item.location,
                      '^[[:space:]]+|[[:space:]]+$', '', 'g') as String)) = lower(:location)
              and item.foundDate between :startDate and :endDate
            order by item.foundDate asc, item.id asc
            """)
    List<FoundItem> findMatchCandidates(
            @Param("itemId") Long itemId,
            @Param("status") FoundItem.Status status,
            @Param("category") String category,
            @Param("location") String location,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
