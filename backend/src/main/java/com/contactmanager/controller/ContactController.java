package com.contactmanager.controller;

import com.contactmanager.dto.ContactPageResponse;
import com.contactmanager.dto.ContactRequest;
import com.contactmanager.dto.ContactResponse;
import com.contactmanager.service.ContactService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    private static final Logger log = LoggerFactory.getLogger(ContactController.class);

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    @PostMapping
    public ResponseEntity<ContactResponse> create(@Valid @RequestBody ContactRequest request,
                                                  Principal principal) {
        Long userId = currentUserId(principal);
        log.info("Processing create-contact request for userId={}", userId);

        ContactResponse response = contactService.create(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ContactResponse> update(@PathVariable Long id,
                                                  @Valid @RequestBody ContactRequest request,
                                                  Principal principal) {
        Long userId = currentUserId(principal);
        log.info("Processing update-contact request id={} for userId={}", id, userId);

        return ResponseEntity.ok(contactService.update(id, request, userId));
    }

    @GetMapping
    public ResponseEntity<ContactPageResponse> list(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Principal principal) {
        Long userId = currentUserId(principal);
        log.info("Processing list-contacts request for userId={}", userId);

        return ResponseEntity.ok(contactService.getContacts(userId, search, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ContactResponse> get(@PathVariable Long id, Principal principal) {
        Long userId = currentUserId(principal);
        log.info("Processing get-contact request id={} for userId={}", id, userId);

        return ResponseEntity.ok(contactService.getContact(id, userId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        Long userId = currentUserId(principal);
        log.info("Processing delete-contact request id={} for userId={}", id, userId);

        contactService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }

    private static Long currentUserId(Principal principal) {
        if (principal == null) {
            throw new AuthenticationCredentialsNotFoundException("Authentication required");
        }
        return Long.valueOf(principal.getName());
    }
}
