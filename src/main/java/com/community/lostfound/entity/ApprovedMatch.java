package com.community.lostfound.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "approved_matches")
public class ApprovedMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lost_report_id", nullable = false, unique = true)
    private LostReport lostReport;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "found_item_id", nullable = false, unique = true)
    private FoundItem foundItem;

    @Column(nullable = false)
    private Instant approvedAt;

    private Instant collectedAt;

    protected ApprovedMatch() {
    }

    public ApprovedMatch(LostReport lostReport, FoundItem foundItem) {
        this.lostReport = lostReport;
        this.foundItem = foundItem;
        this.approvedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public LostReport getLostReport() {
        return lostReport;
    }

    public FoundItem getFoundItem() {
        return foundItem;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public void markCollected() {
        if (collectedAt != null) {
            throw new IllegalStateException("Pickup already recorded");
        }
        collectedAt = Instant.now();
    }

    public Instant getCollectedAt() {
        return collectedAt;
    }
}
