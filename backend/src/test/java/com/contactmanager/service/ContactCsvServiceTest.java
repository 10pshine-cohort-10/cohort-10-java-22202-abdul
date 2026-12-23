package com.contactmanager.service;

import com.contactmanager.dto.ContactEmailDTO;
import com.contactmanager.dto.ContactPhoneDTO;
import com.contactmanager.dto.ContactRequest;
import com.contactmanager.dto.ContactResponse;
import com.contactmanager.dto.CsvImportResult;
import com.contactmanager.exception.InvalidRequestException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContactCsvServiceTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @Mock
    private ContactService contactService;

    private ContactCsvService csvService;

    @BeforeAll
    static void setUpValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @BeforeEach
    void setUp() {
        csvService = new ContactCsvService(contactService, validator);
    }

    private static ContactResponse sampleContact() {
        return new ContactResponse(
                10L, "Jane", "Doe", "Manager",
                List.of(new ContactEmailDTO("work", "jane@work.com"),
                        new ContactEmailDTO("home", "jane@home.com")),
                List.of(new ContactPhoneDTO("mobile", "9876543210")),
                Instant.parse("2026-01-01T00:00:00Z"));
    }

    private static MockMultipartFile csvFile(String content) {
        return new MockMultipartFile("file", "contacts.csv", "text/csv",
                content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void exportsContactsAsCsv() {
        when(contactService.getContacts(5L)).thenReturn(List.of(sampleContact()));

        String csv = new String(csvService.exportContacts(5L), StandardCharsets.UTF_8);

        assertThat(csv).startsWith("firstName,lastName,title,emails,phones\r\n");
        assertThat(csv).contains(
                "Jane,Doe,Manager,work:jane@work.com;home:jane@home.com,mobile:9876543210");
        verify(contactService).getContacts(5L);
    }

    @Test
    void exportEscapesFormulaCellsAndCommas() {
        ContactResponse contact = new ContactResponse(
                11L, "=SUM(A1)", "Doe", "Manager, Senior",
                List.of(), List.of(), Instant.parse("2026-01-01T00:00:00Z"));
        when(contactService.getContacts(5L)).thenReturn(List.of(contact));

        String csv = new String(csvService.exportContacts(5L), StandardCharsets.UTF_8);

        assertThat(csv).contains("'=SUM(A1)");
        assertThat(csv).contains("\"Manager, Senior\"");
    }

    @Test
    void importsValidRowsForAuthenticatedUser() {
        String content = "firstName,lastName,title,emails,phones\r\n"
                + "Jane,Doe,Manager,work:jane@work.com;home:jane@home.com,mobile:9876543210\r\n";

        CsvImportResult result = csvService.importContacts(csvFile(content), 5L);

        assertThat(result.imported()).isEqualTo(1);
        assertThat(result.failed()).isZero();
        assertThat(result.errors()).isEmpty();

        ArgumentCaptor<ContactRequest> captor = ArgumentCaptor.forClass(ContactRequest.class);
        verify(contactService).create(captor.capture(), eq(5L));
        ContactRequest request = captor.getValue();
        assertThat(request.firstName()).isEqualTo("Jane");
        assertThat(request.lastName()).isEqualTo("Doe");
        assertThat(request.title()).isEqualTo("Manager");
        assertThat(request.emails()).containsExactly(
                new ContactEmailDTO("work", "jane@work.com"),
                new ContactEmailDTO("home", "jane@home.com"));
        assertThat(request.phones()).containsExactly(new ContactPhoneDTO("mobile", "9876543210"));
    }

    @Test
    void countsInvalidRowsAndKeepsProcessing() {
        String content = "firstName,lastName,title,emails,phones\r\n"
                + "Jane,Doe,,not-an-email,\r\n"
                + ",Missing,,,\r\n"
                + "Jim,Beam,,,abc\r\n";

        CsvImportResult result = csvService.importContacts(csvFile(content), 5L);

        assertThat(result.imported()).isZero();
        assertThat(result.failed()).isEqualTo(3);
        assertThat(result.errors()).hasSize(3)
                .anyMatch(error -> error.startsWith("Row 2:"))
                .anyMatch(error -> error.startsWith("Row 3:"))
                .anyMatch(error -> error.startsWith("Row 4:"));
        verifyNoInteractions(contactService);
    }

    @Test
    void stripsFormulaGuardWhenImporting() {
        String content = "firstName,lastName,title,emails,phones\r\n'=cmd,Doe,,,\r\n";

        csvService.importContacts(csvFile(content), 5L);

        ArgumentCaptor<ContactRequest> captor = ArgumentCaptor.forClass(ContactRequest.class);
        verify(contactService).create(captor.capture(), eq(5L));
        assertThat(captor.getValue().firstName()).isEqualTo("=cmd");
    }

    @Test
    void rejectsWrongFileType() {
        MockMultipartFile file = new MockMultipartFile("file", "contacts.csv",
                "application/pdf", "data".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> csvService.importContacts(file, 5L))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Unsupported file type");
    }

    @Test
    void rejectsWrongExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "contacts.txt",
                "text/csv", "data".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> csvService.importContacts(file, 5L))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining(".csv extension");
    }

    @Test
    void rejectsOversizedFile() {
        byte[] content = new byte[(int) ContactCsvService.MAX_FILE_SIZE_BYTES + 1];
        MockMultipartFile file = new MockMultipartFile("file", "contacts.csv",
                "text/csv", content);

        assertThatThrownBy(() -> csvService.importContacts(file, 5L))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("at most 1 MB");
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "contacts.csv",
                "text/csv", new byte[0]);

        assertThatThrownBy(() -> csvService.importContacts(file, 5L))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("must not be empty");
    }

    @Test
    void rejectsInvalidHeader() {
        assertThatThrownBy(() -> csvService.importContacts(
                csvFile("name,lastName\r\nJane,Doe\r\n"), 5L))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("CSV header");
    }

    @Test
    void rejectsTooManyRows() {
        StringBuilder content = new StringBuilder("firstName,lastName,title,emails,phones\r\n");
        for (int i = 0; i <= ContactCsvService.MAX_ROWS; i++) {
            content.append("Jane,Doe,,,\r\n");
        }

        assertThatThrownBy(() -> csvService.importContacts(csvFile(content.toString()), 5L))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("at most 1000");
    }
}
