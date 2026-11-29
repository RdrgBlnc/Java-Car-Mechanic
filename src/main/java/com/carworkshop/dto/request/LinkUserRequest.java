package com.carworkshop.dto.request;

import jakarta.validation.constraints.NotBlank;

public record LinkUserRequest(
        @NotBlank(message = "Username is required")
        String username
) {
}
