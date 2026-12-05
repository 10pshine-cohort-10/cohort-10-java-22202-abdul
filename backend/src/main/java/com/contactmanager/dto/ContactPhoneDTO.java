package com.contactmanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContactPhoneDTO(

        @NotBlank(message = "phone label is required")
        @Size(max = 30, message = "phone label must be at most 30 characters")
        String label,

        @NotBlank(message = "phone is required")
        @Pattern(regexp = "^[0-9+()\\-\\s]{7,20}$",
                message = "phone must be 7-20 digits and may contain +, -, spaces or parentheses")
        String phone
) {
}
