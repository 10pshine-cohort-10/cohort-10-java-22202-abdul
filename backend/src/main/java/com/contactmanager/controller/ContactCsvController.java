package com.contactmanager.controller;

import com.contactmanager.dto.CsvImportResult;
import com.contactmanager.service.ContactCsvService;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.util.concurrent.Semaphore;

@RestController
@RequestMapping("/api/contacts")
public class ContactCsvController {

    private static final Logger log = LoggerFactory.getLogger(ContactCsvController.class);
    private static final MediaType CSV_MEDIA_TYPE =
            MediaType.parseMediaType("text/csv; charset=UTF-8");

    private final ContactCsvService contactCsvService;
    private final Semaphore exportSlots;

    @Autowired
    public ContactCsvController(ContactCsvService contactCsvService,
                                @Value("${app.csv.max-concurrent-exports:4}") int maxConcurrentExports) {
        this(contactCsvService, new Semaphore(Math.max(1, maxConcurrentExports)));
    }

    ContactCsvController(ContactCsvService contactCsvService, Semaphore exportSlots) {
        this.contactCsvService = contactCsvService;
        this.exportSlots = exportSlots;
    }

    @GetMapping(value = "/export", produces = "text/csv")
    public void export(Principal principal, HttpServletResponse response) throws IOException {
        Long userId = currentUserId(principal);
        log.info("Processing contact export request for userId={}", userId);

        if (!exportSlots.tryAcquire()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many concurrent exports; try again later");
        }
        Path csvFile = null;
        try {
            csvFile = Files.createTempFile("contacts-export-", ".csv");
            try (OutputStream fileOutput = Files.newOutputStream(csvFile)) {
                contactCsvService.exportContacts(userId, fileOutput);
            }
            response.setContentType(CSV_MEDIA_TYPE.toString());
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment()
                            .filename("contacts.csv", StandardCharsets.UTF_8)
                            .build()
                            .toString());
            response.setContentLengthLong(Files.size(csvFile));
            Files.copy(csvFile, response.getOutputStream());
        } finally {
            try {
                if (csvFile != null) {
                    Files.deleteIfExists(csvFile);
                }
            } finally {
                exportSlots.release();
            }
        }
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvImportResult> importContacts(
            @RequestParam("file") MultipartFile file,
            Principal principal) {
        Long userId = currentUserId(principal);
        log.info("Processing contact import request for userId={}", userId);

        return ResponseEntity.ok(contactCsvService.importContacts(file, userId));
    }

    private static Long currentUserId(Principal principal) {
        if (principal == null) {
            throw new AuthenticationCredentialsNotFoundException("Authentication required");
        }
        return Long.valueOf(principal.getName());
    }
}
