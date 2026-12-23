package com.community.lostfound.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ApproveMatchRequest(
        @NotNull @Positive Long foundItemId,
        @NotNull @AssertTrue Boolean privateDetailVerified
) {
}
