package com.contactmanager.controller;

import com.contactmanager.exception.GlobalExceptionHandler;
import com.contactmanager.exception.UploadExceptionHandler;
import com.contactmanager.repository.UserRepository;
import com.contactmanager.security.AuthSecurityConfig;
import com.contactmanager.security.JwtService;
import com.contactmanager.security.SecurityConfig;
import com.contactmanager.service.ContactCsvService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ContactCsvController.class)
@AutoConfigureMockMvc
@Import({SecurityConfig.class, AuthSecurityConfig.class,
        GlobalExceptionHandler.class, UploadExceptionHandler.class})
class ContactCsvSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ContactCsvService contactCsvService;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private UserRepository userRepository;

    @Test
    void exportRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/contacts/export"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/contacts/export"));
    }

    @Test
    void importRequiresAuthentication() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "contacts.csv", "text/csv",
                "firstName,lastName,title,emails,phones\r\n".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/contacts/import").file(file))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/contacts/import"));
    }
}
