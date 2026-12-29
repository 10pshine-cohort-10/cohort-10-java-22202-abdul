package com.contactmanager.service;

import com.contactmanager.dto.ChangePasswordRequest;
import com.contactmanager.dto.LoginRequest;
import com.contactmanager.dto.LoginResponse;
import com.contactmanager.dto.UserRegistrationRequest;
import com.contactmanager.dto.UserResponse;
import com.contactmanager.entity.User;
import com.contactmanager.exception.DuplicateResourceException;
import com.contactmanager.exception.InvalidRequestException;
import com.contactmanager.exception.ResourceNotFoundException;
import com.contactmanager.repository.UserRepository;
import com.contactmanager.security.JwtService;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private UserService userService;

    private static UserRegistrationRequest request() {
        return new UserRegistrationRequest("Jane", "Doe", "jane@example.com", "9876543210", "password123");
    }

    private static DataIntegrityViolationException uniqueViolation(String constraintName) {
        SQLException sql = new SQLException("duplicate key value violates unique constraint", "23505");
        return new DataIntegrityViolationException(
                "could not execute statement",
                new ConstraintViolationException("insert into users", sql, constraintName));
    }

    private static User savedUser() {
        User user = new User();
        user.setId(1L);
        user.setFirstName("Jane");
        user.setLastName("Doe");
        user.setEmail("jane@example.com");
        user.setPhone("9876543210");
        user.setPasswordHash("$2a$10$hashed");
        user.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return user;
    }

    @Test
    void registersNewUserAndHashesPassword() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenReturn(savedUser());

        UserResponse response = userService.register(request());

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("jane@example.com");
        assertThat(response.phone()).isEqualTo("9876543210");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("$2a$10$hashed");
        assertThat(captor.getValue().getPasswordHash()).doesNotContain("password123");
        verify(passwordEncoder).encode("password123");
    }

    @Test
    void rejectsDuplicateEmail() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Email");

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void rejectsDuplicatePhone() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Phone");

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void mapsConcurrentDuplicateInsertToDuplicateResourceException() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class)))
                .thenThrow(uniqueViolation("uk_users_email"));

        assertThatThrownBy(() -> userService.register(request()))
                .isInstanceOf(DuplicateResourceException.class);

        verify(userRepository).save(any(User.class));
    }

    @Test
    void rethrowsUnrelatedIntegrityViolationInsteadOfReportingConflict() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("null value in column"));

        assertThatThrownBy(() -> userService.register(request()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rethrowsUniqueViolationOnUnrelatedConstraint() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class)))
                .thenThrow(uniqueViolation("users_pkey"));

        assertThatThrownBy(() -> userService.register(request()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rethrowsUniqueViolationWhenConstraintNameIsAbsent() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "duplicate key value violates unique constraint",
                        new SQLException("duplicate key value violates unique constraint", "23505")));

        // A 23505 with no constraint name cannot be confirmed as an account-key
        // collision, so the integrity violation must surface instead of a 409.
        assertThatThrownBy(() -> userService.register(request()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rethrowsAccountKeyConstraintWhenSqlStateIsNotUniqueViolation() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "insert or update on table \"users\" violates constraint",
                        new ConstraintViolationException(
                                "insert into users",
                                new SQLException("check constraint violation", "23514"),
                                "uk_users_email")));

        // Even with an account-key constraint name, a non-23505 SQLSTATE is not a
        // unique-key conflict and must be rethrown.
        assertThatThrownBy(() -> userService.register(request()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsRegistrationWithPhoneOnly() {
        UserRegistrationRequest phoneOnly =
                new UserRegistrationRequest("Jane", "Doe", null, "9876543210", "password123");
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenReturn(savedUser());

        UserResponse response = userService.register(phoneOnly);

        assertThat(response.phone()).isEqualTo("9876543210");
        verify(userRepository, never()).existsByEmail(any());
    }

    @Test
    void rejectsRegistrationWhenNormalizedEmailExceedsColumnLimit() {
        String oversized = "\u0130".repeat(64) + "@"
                + "a".repeat(63) + "."
                + "b".repeat(63) + "."
                + "c".repeat(61);

        assertThatThrownBy(() -> userService.register(
                new UserRegistrationRequest("Jane", "Doe", oversized, null, "password123")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("email must be at most 255 characters");

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void normalizesEmailBeforeDuplicateCheckAndSave() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenReturn(savedUser());

        userService.register(new UserRegistrationRequest(
                " Jane ", " Doe ", "  Jane@Example.COM  ", null, "password123"));

        verify(userRepository).existsByEmail("jane@example.com");
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Jane");
        assertThat(captor.getValue().getLastName()).isEqualTo("Doe");
        assertThat(captor.getValue().getEmail()).isEqualTo("jane@example.com");
    }

    @Test
    void loginTrimsAndLowercasesEmailIdentifier() {
        when(userRepository.findByEmail("jane@example.com")).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("password123", "$2a$10$hashed")).thenReturn(true);
        when(jwtService.generateToken("1", 0)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        userService.login(new LoginRequest("  JANE@EXAMPLE.COM  ", "password123"));

        verify(userRepository).findByEmail("jane@example.com");
        verify(jwtService).generateToken("1", 0);
    }

    @Test
    void logsInWithEmailAndReturnsToken() {
        when(userRepository.findByEmail("jane@example.com")).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("password123", "$2a$10$hashed")).thenReturn(true);
        when(jwtService.generateToken("1", 0)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        LoginResponse response = userService.login(new LoginRequest("jane@example.com", "password123"));

        assertThat(response.accessToken()).isEqualTo("jwt-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600L);
    }

    @Test
    void logsInWithPhoneWhenEmailNotFound() {
        when(userRepository.findByEmail("9876543210")).thenReturn(Optional.empty());
        when(userRepository.findByPhone("9876543210")).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("password123", "$2a$10$hashed")).thenReturn(true);
        when(jwtService.generateToken("1", 0)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        LoginResponse response = userService.login(new LoginRequest("9876543210", "password123"));

        assertThat(response.accessToken()).isEqualTo("jwt-token");
    }

    @Test
    void rejectsLoginWithWrongPassword() {
        when(userRepository.findByEmail("jane@example.com")).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("wrong-password", "$2a$10$hashed")).thenReturn(false);

        assertThatThrownBy(() -> userService.login(new LoginRequest("jane@example.com", "wrong-password")))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtService, never()).generateToken(any(), anyInt());
    }

    @Test
    void changesPasswordWhenCurrentPasswordMatches() {
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("currentPass1", "$2a$10$hashed")).thenReturn(true);
        when(passwordEncoder.matches("newPass123", "$2a$10$hashed")).thenReturn(false);
        when(passwordEncoder.encode("newPass123")).thenReturn("$2a$10$newhash");

        userService.changePassword(1L,
                new ChangePasswordRequest("currentPass1", "newPass123", "newPass123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("$2a$10$newhash");
        assertThat(captor.getValue().getPasswordHash()).doesNotContain("newPass123");
        assertThat(captor.getValue().getTokenVersion()).isEqualTo(1);
        verify(passwordEncoder).encode("newPass123");
    }

    @Test
    void loginUsesCurrentTokenVersionAfterPasswordChange() {
        User user = savedUser();
        user.setTokenVersion(2);
        when(userRepository.findByEmail("jane@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "$2a$10$hashed")).thenReturn(true);
        when(jwtService.generateToken("1", 2)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        userService.login(new LoginRequest("jane@example.com", "password123"));

        verify(jwtService).generateToken("1", 2);
    }

    @Test
    void rejectsChangeWhenCurrentPasswordIsIncorrect() {
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("wrongPass1", "$2a$10$hashed")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword(1L,
                new ChangePasswordRequest("wrongPass1", "newPass123", "newPass123")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Current password is incorrect");

        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsReusingCurrentPassword() {
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("currentPass1", "$2a$10$hashed")).thenReturn(true);

        assertThatThrownBy(() -> userService.changePassword(1L,
                new ChangePasswordRequest("currentPass1", "currentPass1", "currentPass1")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("different from the current password");

        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsChangeForMissingUser() {
        when(userRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.changePassword(99L,
                new ChangePasswordRequest("currentPass1", "newPass123", "newPass123")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found");

        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsLoginForUnknownUser() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByPhone("ghost@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.matches(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> userService.login(new LoginRequest("ghost@example.com", "password123")))
                .isInstanceOf(BadCredentialsException.class);

        // Still performs a BCrypt comparison against a dummy hash so the path
        // costs the same as a wrong password (no account-existence timing signal).
        verify(passwordEncoder).matches(any(), any());
        verify(jwtService, never()).generateToken(any(), anyInt());
    }
}
