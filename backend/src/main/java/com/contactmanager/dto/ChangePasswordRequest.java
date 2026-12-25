package com.contactmanager.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.nio.charset.StandardCharsets;

public record ChangePasswordRequest(

        @NotBlank(message = "currentPassword is required")
        @Size(max = 100, message = "currentPassword must be at most 100 characters")
        String currentPassword,

        @NotBlank(message = "newPassword is required")
        @Size(min = 8, max = 100, message = "newPassword must be between 8 and 100 characters")
        String newPassword,

        @NotBlank(message = "confirmPassword is required")
        String confirmPassword
) {

    @AssertTrue(message = "newPassword and confirmPassword do not match")
    public boolean isNewPasswordConfirmed() {
        return newPassword != null && newPassword.equals(confirmPassword);
    }

    @AssertTrue(message = "newPassword must be at most 72 bytes when UTF-8 encoded")
    public boolean isNewPasswordWithinByteLimit() {
        return newPassword == null
                || newPassword.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
