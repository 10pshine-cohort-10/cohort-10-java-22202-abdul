package com.contactmanager.service;

import com.contactmanager.dto.LoginRequest;
import com.contactmanager.dto.LoginResponse;
import com.contactmanager.dto.UserRegistrationRequest;
import com.contactmanager.dto.UserResponse;
import com.contactmanager.entity.User;
import com.contactmanager.exception.DuplicateResourceException;
import com.contactmanager.repository.UserRepository;
import com.contactmanager.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public UserResponse register(UserRegistrationRequest request) {
        String email = normalizeEmail(request.email());
        String phone = normalize(request.phone());

        if (email != null && userRepository.existsByEmail(email)) {
            log.warn("Registration rejected: email already registered");
            throw new DuplicateResourceException("Email is already registered");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            log.warn("Registration rejected: phone already registered");
            throw new DuplicateResourceException("Phone number is already registered");
        }

        User user = new User();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        User saved = userRepository.save(user);
        log.info("Registered new user with id={}", saved.getId());

        return new UserResponse(
                saved.getId(),
                saved.getFirstName(),
                saved.getLastName(),
                saved.getEmail(),
                saved.getPhone(),
                saved.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String identifier = request.emailOrPhone().trim();

        Optional<User> found = userRepository.findByEmail(identifier.toLowerCase(Locale.ROOT));
        if (found.isEmpty()) {
            found = userRepository.findByPhone(identifier);
        }

        User user = found.orElseThrow(() -> {
            log.warn("Authentication failed");
            return new BadCredentialsException("Invalid credentials");
        });

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn("Authentication failed");
            throw new BadCredentialsException("Invalid credentials");
        }

        String token = jwtService.generateToken(String.valueOf(user.getId()));
        log.info("Authentication succeeded for userId={}", user.getId());

        return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds());
    }

    private static String normalizeEmail(String value) {
        String normalized = normalize(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
