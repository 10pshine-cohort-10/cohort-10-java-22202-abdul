package com.contactmanager.controller;

import com.contactmanager.dto.ContactEmailDTO;
import com.contactmanager.dto.ContactPageResponse;
import com.contactmanager.dto.ContactPhoneDTO;
import com.contactmanager.dto.ContactResponse;
import com.contactmanager.exception.GlobalExceptionHandler;
import com.contactmanager.exception.InvalidRequestException;
import com.contactmanager.exception.ResourceNotFoundException;
import com.contactmanager.service.ContactService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.security.Principal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ContactController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class ContactControllerTest {

    private static final String VALID_REQUEST = """
            {
              "firstName": "Jane",
              "lastName": "Doe",
              "title": "Manager",
              "emails": [
                {"label": "work", "email": "jane@work.com"},
                {"label": "home", "email": "jane@home.com"}
              ],
              "phones": [
                {"label": "mobile", "phone": "9876543210"}
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ContactService contactService;

    private static ContactResponse sampleResponse() {
        return new ContactResponse(
                10L, "Jane", "Doe", "Manager",
                List.of(new ContactEmailDTO("work", "jane@work.com"),
                        new ContactEmailDTO("home", "jane@home.com")),
                List.of(new ContactPhoneDTO("mobile", "9876543210")),
                Instant.parse("2026-01-01T00:00:00Z"));
    }

    private static Principal principal() {
        return () -> "5";
    }

    private static MockHttpServletRequestBuilder authorizedPost(String body) {
        return post("/api/contacts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .principal(principal());
    }

    @Test
    void createContactReturns201WithSavedContact() throws Exception {
        when(contactService.create(any(), eq(5L))).thenReturn(sampleResponse());

        mockMvc.perform(authorizedPost(VALID_REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.firstName").value("Jane"))
                .andExpect(jsonPath("$.title").value("Manager"))
                .andExpect(jsonPath("$.emails.length()").value(2))
                .andExpect(jsonPath("$.emails[0].label").value("work"))
                .andExpect(jsonPath("$.phones.length()").value(1));

        verify(contactService).create(any(), eq(5L));
    }

    @Test
    void ownershipComesFromAuthenticatedUserNotPayload() throws Exception {
        when(contactService.create(any(), eq(5L))).thenReturn(sampleResponse());
        String bodyWithForgedOwner = VALID_REQUEST.replaceFirst("\\{",
                "{\n  \"userId\": 999,\n  \"ownerId\": 999,");

        mockMvc.perform(authorizedPost(bodyWithForgedOwner))
                .andExpect(status().isCreated());

        verify(contactService).create(any(), eq(5L));
    }

    @Test
    void missingRequiredFieldsReturns400() throws Exception {
        String body = """
                {
                  "firstName": "",
                  "lastName": "Doe",
                  "emails": []
                }
                """;

        mockMvc.perform(authorizedPost(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(contactService);
    }

    @Test
    void normalizedEmailTooLongReturns400() throws Exception {
        when(contactService.create(any(), eq(5L)))
                .thenThrow(new InvalidRequestException("email must be at most 255 characters"));

        mockMvc.perform(authorizedPost(VALID_REQUEST))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("email must be at most 255 characters"));
    }

    @Test
    void invalidNestedEmailReturns400() throws Exception {
        String body = """
                {
                  "firstName": "Jane",
                  "lastName": "Doe",
                  "emails": [
                    {"label": "", "email": "not-an-email"}
                  ]
                }
                """;

        mockMvc.perform(authorizedPost(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(contactService);
    }

    @Test
    void updateContactReturns200WithUpdatedContact() throws Exception {
        ContactResponse updated = new ContactResponse(
                10L, "Janet", "Smith", "Director",
                List.of(new ContactEmailDTO("work", "janet@work.com")),
                List.of(new ContactPhoneDTO("home", "1234567")),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(contactService.update(eq(10L), any(), eq(5L))).thenReturn(updated);

        mockMvc.perform(put("/api/contacts/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST)
                        .principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.firstName").value("Janet"))
                .andExpect(jsonPath("$.lastName").value("Smith"))
                .andExpect(jsonPath("$.title").value("Director"))
                .andExpect(jsonPath("$.emails[0].email").value("janet@work.com"))
                .andExpect(jsonPath("$.phones[0].phone").value("1234567"));

        verify(contactService).update(eq(10L), any(), eq(5L));
    }

    @Test
    void updateOwnershipComesFromAuthenticatedUserNotPayload() throws Exception {
        when(contactService.update(eq(10L), any(), eq(5L))).thenReturn(sampleResponse());
        String bodyWithForgedOwner = VALID_REQUEST.replaceFirst("\\{",
                "{\n  \"userId\": 999,\n  \"ownerId\": 999,");

        mockMvc.perform(put("/api/contacts/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithForgedOwner)
                        .principal(principal()))
                .andExpect(status().isOk());

        verify(contactService).update(eq(10L), any(), eq(5L));
    }

    @Test
    void updateMissingOrForeignContactReturns404() throws Exception {
        when(contactService.update(eq(99L), any(), eq(5L)))
                .thenThrow(new ResourceNotFoundException("Contact not found"));

        mockMvc.perform(put("/api/contacts/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST)
                        .principal(principal()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Contact not found"));
    }

    @Test
    void updateWithInvalidBodyReturns400() throws Exception {
        String body = """
                {
                  "firstName": "",
                  "lastName": "Doe"
                }
                """;

        mockMvc.perform(put("/api/contacts/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .principal(principal()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(contactService);
    }

    @Test
    void deleteContactReturns204() throws Exception {
        mockMvc.perform(delete("/api/contacts/10").principal(principal()))
                .andExpect(status().isNoContent());

        verify(contactService).delete(10L, 5L);
    }

    @Test
    void deleteMissingOrForeignContactReturns404() throws Exception {
        doThrow(new ResourceNotFoundException("Contact not found"))
                .when(contactService).delete(99L, 5L);

        mockMvc.perform(delete("/api/contacts/99").principal(principal()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Contact not found"));
    }

    private static ContactPageResponse pageResponse(int currentPage, int pageSize,
                                                     long totalElements, int totalPages,
                                                     boolean first, boolean last) {
        return new ContactPageResponse(List.of(sampleResponse()), currentPage, pageSize,
                totalElements, totalPages, first, last);
    }

    @Test
    void listContactsReturnsCurrentUsersContactsPage() throws Exception {
        when(contactService.getContacts(5L, null, 0, 10))
                .thenReturn(pageResponse(0, 10, 1, 1, true, true));

        mockMvc.perform(get("/api/contacts").principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].emails.length()").value(2))
                .andExpect(jsonPath("$.content[0].phones.length()").value(1))
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.pageSize").value(10))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        verify(contactService).getContacts(5L, null, 0, 10);
    }

    @Test
    void listContactsSupportsPageAndSize() throws Exception {
        when(contactService.getContacts(5L, null, 2, 5))
                .thenReturn(pageResponse(2, 5, 11, 3, false, true));

        mockMvc.perform(get("/api/contacts")
                        .param("page", "2")
                        .param("size", "5")
                        .principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPage").value(2))
                .andExpect(jsonPath("$.pageSize").value(5))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        verify(contactService).getContacts(5L, null, 2, 5);
    }

    @Test
    void invalidPaginationReturns400() throws Exception {
        when(contactService.getContacts(5L, null, -1, 10))
                .thenThrow(new InvalidRequestException("page must be greater than or equal to 0"));

        mockMvc.perform(get("/api/contacts")
                        .param("page", "-1")
                        .principal(principal()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("page must be greater than or equal to 0"));
    }

    @Test
    void searchContactsReturnsMatchesForAuthenticatedUser() throws Exception {
        when(contactService.getContacts(5L, "Abdul", 0, 10))
                .thenReturn(pageResponse(0, 10, 1, 1, true, true));

        mockMvc.perform(get("/api/contacts")
                        .param("search", "Abdul")
                        .principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(10));

        verify(contactService).getContacts(5L, "Abdul", 0, 10);
    }

    @Test
    void paginatedSearchUsesPageAndSize() throws Exception {
        when(contactService.getContacts(5L, "Abdul", 1, 5))
                .thenReturn(pageResponse(1, 5, 6, 2, false, true));

        mockMvc.perform(get("/api/contacts")
                        .param("page", "1")
                        .param("size", "5")
                        .param("search", "Abdul")
                        .principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.currentPage").value(1))
                .andExpect(jsonPath("$.pageSize").value(5));

        verify(contactService).getContacts(5L, "Abdul", 1, 5);
    }

    @Test
    void invalidSearchTermReturns400() throws Exception {
        when(contactService.getContacts(5L, "   ", 0, 10))
                .thenThrow(new InvalidRequestException("search must not be blank"));

        mockMvc.perform(get("/api/contacts")
                        .param("search", "   ")
                        .principal(principal()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("search must not be blank"));
    }

    @Test
    void getContactReturnsContactDetails() throws Exception {
        when(contactService.getContact(10L, 5L)).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/contacts/10").principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.firstName").value("Jane"))
                .andExpect(jsonPath("$.emails[1].label").value("home"))
                .andExpect(jsonPath("$.phones[0].label").value("mobile"));

        verify(contactService).getContact(10L, 5L);
    }

    @Test
    void getMissingContactReturns404() throws Exception {
        when(contactService.getContact(99L, 5L))
                .thenThrow(new ResourceNotFoundException("Contact not found"));

        mockMvc.perform(get("/api/contacts/99").principal(principal()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Contact not found"));
    }

    @Test
    void getAnotherUsersContactReturns404() throws Exception {
        when(contactService.getContact(10L, 5L))
                .thenThrow(new ResourceNotFoundException("Contact not found"));

        mockMvc.perform(get("/api/contacts/10").principal(principal()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
