package com.carworkshop.dto.request;

import jakarta.validation.constraints.Size;

/** Optional body when creating a quote, or the reason when rejecting one. */
public record QuoteRequest(
        @Size(max = 300, message = "Notes can have at most 300 characters")
        String notes
) {
}
