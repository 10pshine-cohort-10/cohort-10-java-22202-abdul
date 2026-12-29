package com.contactmanager.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.contactmanager.config.StartupLogging;
import com.contactmanager.dto.ChangePasswordRequest;
import com.contactmanager.dto.ContactRequest;
import com.contactmanager.dto.LoginRequest;
import com.contactmanager.dto.UserRegistrationRequest;
import com.contactmanager.entity.Contact;
import com.contactmanager.entity.User;
import com.contactmanager.exception.GlobalExceptionHandler;
import com.contactmanager.repository.ContactRepository;
import com.contactmanager.repository.UserRepository;
import com.contactmanager.security.JwtService;
import com.contactmanager.service.ContactService;
import com.contactmanager.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationLoggingTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ContactRepository contactRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    private static User user(long id) {
        User user = new User();
        user.setId(id);
        user.setFirstName("Jane");
        user.setLastName("Doe");
        user.setEmail("jane@example.com");
        user.setPhone("9876543210");
        user.setPasswordHash("$2a$10$hashed");
        user.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return user;
    }

    @Test
    void logsApplicationStartupAtInfo() {
        Environment environment = mock(Environment.class);
        when(environment.getProperty("spring.application.name", "application"))
                .thenReturn("ContactManagementSystem");
        when(environment.getProperty("server.port", "8080")).thenReturn("8080");
        when(environment.getProperty("local.server.port", "8080")).thenReturn("8080");
        when(environment.getActiveProfiles()).thenReturn(new String[]{"dev"});

        ListAppender<ILoggingEvent> appender = attach(StartupLogging.class);
        try {
            new StartupLogging(environment).logApplicationStartup();
        } finally {
            detach(StartupLogging.class, appender);
        }

        assertThat(appender.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage())
                    .contains("ContactManagementSystem", "8080", "dev");
        });
    }

    @Test
    void logsDefaultProfilesWhenNoActiveProfiles() {
        Environment environment = mock(Environment.class);
        when(environment.getProperty("spring.application.name", "application"))
                .thenReturn("ContactManagementSystem");
        when(environment.getProperty("server.port", "8080")).thenReturn("8080");
        when(environment.getProperty("local.server.port", "8080")).thenReturn("8080");
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        when(environment.getDefaultProfiles()).thenReturn(new String[]{"default"});

        ListAppender<ILoggingEvent> appender = attach(StartupLogging.class);
        try {
            new StartupLogging(environment).logApplicationStartup();
        } finally {
            detach(StartupLogging.class, appender);
        }

        assertThat(appender.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage())
                    .contains("ContactManagementSystem", "8080", "default");
        });
    }

    @Test
    void logsUserEventsWithoutSensitiveValues() {
        UserService userService = new UserService(userRepository, passwordEncoder, jwtService);
        ListAppender<ILoggingEvent> appender = attach(UserService.class);
        try {
            User saved = user(1L);
            when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
            when(userRepository.existsByPhone("9876543210")).thenReturn(false);
            when(passwordEncoder.encode("password123")).thenReturn("$2a$10$hashed");
            when(userRepository.save(any(User.class))).thenReturn(saved);
            userService.register(new UserRegistrationRequest("Jane", "Doe",
                    "jane@example.com", "9876543210", "password123"));

            when(userRepository.findByEmail("jane@example.com")).thenReturn(Optional.of(saved));
            when(passwordEncoder.matches("password123", "$2a$10$hashed")).thenReturn(true);
            when(jwtService.generateToken("1", 0)).thenReturn("jwt-token");
            when(jwtService.getExpirationSeconds()).thenReturn(3600L);
            userService.login(new LoginRequest("jane@example.com", "password123"));

            when(passwordEncoder.matches("wrong-password", "$2a$10$hashed")).thenReturn(false);
            assertThatThrownBy(() -> userService.login(
                    new LoginRequest("jane@example.com", "wrong-password")))
                    .isInstanceOf(BadCredentialsException.class);

            when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));
            when(passwordEncoder.matches("currentPass1", "$2a$10$hashed")).thenReturn(true);
            when(passwordEncoder.matches("newPass123", "$2a$10$hashed")).thenReturn(false);
            when(passwordEncoder.encode("newPass123")).thenReturn("$2a$10$newhash");
            userService.changePassword(1L,
                    new ChangePasswordRequest("currentPass1", "newPass123", "newPass123"));
        } finally {
            detach(UserService.class, appender);
        }

        List<String> messages = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();

        assertThat(messages).anyMatch(message -> message.contains("Registered new user with id=1"));
        assertThat(messages).anyMatch(message -> message.contains("Authentication succeeded for userId=1"));
        assertThat(messages).anyMatch(message -> message.contains("Authentication failed"));
        assertThat(messages).anyMatch(message -> message.contains("Password changed for userId=1"));
        assertThat(messages).noneMatch(message -> message.contains("password123")
                || message.contains("currentPass1")
                || message.contains("newPass123")
                || message.contains("jwt-token"));
    }

    @Test
    void logsContactChanges() {
        ContactService contactService = new ContactService(contactRepository, userRepository);
        ListAppender<ILoggingEvent> appender = attach(ContactService.class);
        try {
            User owner = user(5L);
            when(userRepository.findById(5L)).thenReturn(Optional.of(owner));
            when(contactRepository.save(any(Contact.class))).thenAnswer(invocation -> {
                Contact contact = invocation.getArgument(0);
                contact.setId(10L);
                contact.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
                return contact;
            });
            contactService.create(new ContactRequest("Jane", "Doe", null, null, null), 5L);

            Contact existing = new Contact();
            existing.setId(10L);
            existing.setUser(owner);
            when(contactRepository.findByIdAndUserId(10L, 5L)).thenReturn(Optional.of(existing));
            when(contactRepository.findByIdAndUserIdForUpdate(10L, 5L)).thenReturn(Optional.of(existing));
            contactService.update(10L,
                    new ContactRequest("Janet", "Smith", null, null, null), 5L);
            contactService.delete(10L, 5L);
        } finally {
            detach(ContactService.class, appender);
        }

        List<String> messages = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();

        assertThat(messages).anyMatch(message -> message.contains("Created contact id=10"));
        assertThat(messages).anyMatch(message -> message.contains("Updated contact id=10"));
        assertThat(messages).anyMatch(message -> message.contains("Deleted contact id=10"));
    }

    @Test
    void logsUnexpectedErrorsAtErrorLevel() {
        ListAppender<ILoggingEvent> appender = attach(GlobalExceptionHandler.class);
        try {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/test");
            new GlobalExceptionHandler().handleUnexpected(new IllegalStateException("boom"), request);
        } finally {
            detach(GlobalExceptionHandler.class, appender);
        }

        assertThat(appender.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getFormattedMessage()).contains("Unhandled exception");
        });
    }

    private static ListAppender<ILoggingEvent> attach(Class<?> loggerClass) {
        Logger logger = (Logger) LoggerFactory.getLogger(loggerClass);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private static void detach(Class<?> loggerClass, ListAppender<ILoggingEvent> appender) {
        ((Logger) LoggerFactory.getLogger(loggerClass)).detachAppender(appender);
        appender.stop();
    }
}
