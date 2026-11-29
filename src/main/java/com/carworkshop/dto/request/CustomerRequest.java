package com.carworkshop.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Used both to register and to update a customer. */
public record CustomerRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 60, message = "First name can have at most 60 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 60, message = "Last name can have at most 60 characters")
        String lastName,

        @NotBlank(message = "Phone is required")
        @Pattern(regexp = "^\\+?[0-9 ]{7,20}$", message = "Phone must have 7-20 digits and may start with +")
        String phone,

        @Email(message = "Email is not valid")
        @Size(max = 120, message = "Email can have at most 120 characters")
        String email,

        @Size(max = 200, message = "Address can have at most 200 characters")
        String address,

        @Size(max = 500, message = "Notes can have at most 500 characters")
        String notes
) {
}
