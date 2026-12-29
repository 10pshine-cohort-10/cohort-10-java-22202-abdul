package com.contactmanager.dto;

import java.time.Instant;

public record UserProfileResponse(
        String firstName,
        String lastName,
        String email,
        String phone,
        Instant createdAt
) {
}
