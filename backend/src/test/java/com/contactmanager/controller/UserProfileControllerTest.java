package com.contactmanager.controller;

import com.contactmanager.dto.UserProfileResponse;
import com.contactmanager.exception.GlobalExceptionHandler;
import com.contactmanager.exception.InvalidRequestException;
import com.contactmanager.exception.ResourceNotFoundException;
import com.contactmanager.service.UserProfileService;
import com.contactmanager.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.security.Principal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UserProfileController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class UserProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserProfileService userProfileService;

    @MockBean
    private UserService userService;

    private static final String CHANGE_PASSWORD_BODY = """
            {
              "currentPassword": "currentPass1",
              "newPassword": "newPass123",
              "confirmPassword": "newPass123"
            }
            """;

    private static Principal principal() {
        return () -> "5";
    }

    private static UserProfileResponse profile() {
        return new UserProfileResponse("Jane", "Doe", "jane@example.com",
                "9876543210", Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void returnsAuthenticatedUsersProfile() throws Exception {
        when(userProfileService.getProfile(5L)).thenReturn(profile());

        mockMvc.perform(get("/api/users/me").principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Jane"))
                .andExpect(jsonPath("$.lastName").value("Doe"))
                .andExpect(jsonPath("$.email").value("jane@example.com"))
                .andExpect(jsonPath("$.phone").value("9876543210"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        verify(userProfileService).getProfile(5L);
    }

    @Test
    void ignoresUserIdFromRequest() throws Exception {
        when(userProfileService.getProfile(5L)).thenReturn(profile());

        mockMvc.perform(get("/api/users/me")
                        .param("userId", "999")
                        .principal(principal()))
                .andExpect(status().isOk());

        verify(userProfileService).getProfile(5L);
    }

    @Test
    void changesPasswordForAuthenticatedUser() throws Exception {
        mockMvc.perform(put("/api/users/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CHANGE_PASSWORD_BODY)
                        .principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed successfully"));

        verify(userService).changePassword(eq(5L), any());
    }

    @Test
    void incorrectCurrentPasswordReturns400() throws Exception {
        doThrow(new InvalidRequestException("Current password is incorrect"))
                .when(userService).changePassword(eq(5L), any());

        mockMvc.perform(put("/api/users/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CHANGE_PASSWORD_BODY)
                        .principal(principal()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
    }

    @Test
    void passwordMismatchReturns400() throws Exception {
        String body = """
                {
                  "currentPassword": "currentPass1",
                  "newPassword": "newPass123",
                  "confirmPassword": "otherPass123"
                }
                """;

        mockMvc.perform(put("/api/users/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .principal(principal()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("newPassword and confirmPassword do not match"));

        verifyNoInteractions(userService);
    }

    @Test
    void weakNewPasswordReturns400() throws Exception {
        String body = """
                {
                  "currentPassword": "currentPass1",
                  "newPassword": "short",
                  "confirmPassword": "short"
                }
                """;

        mockMvc.perform(put("/api/users/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .principal(principal()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("newPassword must be between 8 and 100 characters"));

        verifyNoInteractions(userService);
    }

    @Test
    void missingUserReturns404() throws Exception {
        when(userProfileService.getProfile(5L))
                .thenThrow(new ResourceNotFoundException("User not found"));

        mockMvc.perform(get("/api/users/me").principal(principal()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("User not found"));
    }
}
