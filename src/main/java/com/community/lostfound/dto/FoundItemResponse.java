package com.community.lostfound.dto;

import com.community.lostfound.entity.FoundItem;

import java.time.LocalDate;

public record FoundItemResponse(
        Long id,
        String category,
        String location,
        LocalDate foundDate,
        String description,
        FoundItem.Status status
) {
    public static FoundItemResponse from(FoundItem item) {
        return new FoundItemResponse(
                item.getId(),
                item.getCategory(),
                item.getLocation(),
                item.getFoundDate(),
                item.getDescription(),
                item.getStatus()
        );
    }
}
