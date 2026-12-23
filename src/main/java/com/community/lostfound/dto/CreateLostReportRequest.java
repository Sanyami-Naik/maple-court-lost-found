package com.community.lostfound.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateLostReportRequest(
        @NotBlank @Pattern(regexp = ItemOptions.CATEGORY, message = "Invalid category") String category,
        @NotBlank @Pattern(regexp = ItemOptions.LOCATION, message = "Invalid location") String location,
        @NotNull @PastOrPresent LocalDate lostDate,
        @NotBlank @Size(max = 500) String privateDetail
) {
    @JsonAnySetter
    public void rejectOwnerField(String field, Object value) {
        if ("resident_id".equals(field) || "residentId".equals(field) || "resident".equals(field)) {
            throw new IllegalArgumentException("Report ownership is assigned by the server");
        }
    }
}
