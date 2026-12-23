package com.community.lostfound.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateFoundItemRequest(
        @NotBlank @Pattern(regexp = ItemOptions.CATEGORY, message = "Invalid category") String category,
        @NotBlank @Pattern(regexp = ItemOptions.LOCATION, message = "Invalid location") String location,
        @NotNull @PastOrPresent LocalDate foundDate,
        @NotBlank @Size(max = 500) String description
) {
}
