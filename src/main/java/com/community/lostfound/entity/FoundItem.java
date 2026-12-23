package com.community.lostfound.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "found_items")
public class FoundItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String location;

    @Column(nullable = false)
    private LocalDate foundDate;

    @Column(nullable = false, length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.AVAILABLE;

    public enum Status {
        AVAILABLE,
        RESERVED,
        COLLECTED
    }

    protected FoundItem() {
    }

    public FoundItem(String category, String location,
                     LocalDate foundDate, String description) {
        this.category = category;
        this.location = location;
        this.foundDate = foundDate;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public String getCategory() {
        return category;
    }

    public String getLocation() {
        return location;
    }

    public LocalDate getFoundDate() {
        return foundDate;
    }

    public String getDescription() {
        return description;
    }

    public void reserve() {
        if (status != Status.AVAILABLE) {
            throw new IllegalStateException("Item is not available");
        }
        status = Status.RESERVED;
    }

    public void markCollected() {
        if (status != Status.RESERVED) {
            throw new IllegalStateException("Item is not reserved");
        }
        status = Status.COLLECTED;
    }

    public Status getStatus() {
        return status;
    }
}
