package com.community.lostfound.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "lost_reports")
public class LostReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Only reports created before ownership was introduced may have no resident.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resident_id", nullable = true)
    private AppUser resident;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String location;

    @Column(nullable = false)
    private LocalDate lostDate;

    @Column(nullable = false, length = 500)
    private String privateDetail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.SUBMITTED;

    public enum Status {
        SUBMITTED,
        READY_FOR_PICKUP,
        COLLECTED
    }

    protected LostReport() {
    }

    public LostReport(String category, String location,
                      LocalDate lostDate, String privateDetail, AppUser resident) {
        if (resident == null || resident.getRole() != AppUser.Role.RESIDENT) {
            throw new IllegalArgumentException("A resident is required for a new report");
        }
        this.resident = resident;
        this.category = category;
        this.location = location;
        this.lostDate = lostDate;
        this.privateDetail = privateDetail;
    }

    public Long getId() {
        return id;
    }

    public AppUser getResident() {
        return resident;
    }

    public String getCategory() {
        return category;
    }

    public String getLocation() {
        return location;
    }

    public LocalDate getLostDate() {
        return lostDate;
    }

    public String getPrivateDetail() {
        return privateDetail;
    }

    public void markReadyForPickup() {
        if (status != Status.SUBMITTED) {
            throw new IllegalStateException("Report is not submitted");
        }
        status = Status.READY_FOR_PICKUP;
    }

    public void markCollected() {
        if (status != Status.READY_FOR_PICKUP) {
            throw new IllegalStateException("Report is not ready for pickup");
        }
        status = Status.COLLECTED;
    }

    public Status getStatus() {
        return status;
    }
}
