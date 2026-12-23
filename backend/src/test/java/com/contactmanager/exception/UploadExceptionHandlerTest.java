package com.contactmanager.exception;

import com.contactmanager.dto.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import static org.assertj.core.api.Assertions.assertThat;

class UploadExceptionHandlerTest {

    private final UploadExceptionHandler handler = new UploadExceptionHandler();

    @Test
    void oversizedUploadReturns413() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/contacts/import");

        ResponseEntity<ErrorResponse> response =
                handler.handleTooLarge(new MaxUploadSizeExceededException(2_000_000), request);

        assertThat(response.getStatusCode().value()).isEqualTo(413);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Uploaded file is too large");
        assertThat(response.getBody().path()).isEqualTo("/api/contacts/import");
    }

    @Test
    void malformedMultipartReturns400() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/contacts/import");

        ResponseEntity<ErrorResponse> response =
                handler.handleMultipart(new MultipartException("bad"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Malformed multipart request");
    }
}
