package com.contactmanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(

        @NotBlank(message = "email or phone is required")
        String emailOrPhone,

        @NotBlank(message = "password is required")
        @Size(max = 100, message = "password must be at most 100 characters")
        String password
) {
}
