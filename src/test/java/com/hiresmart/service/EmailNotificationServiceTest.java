package com.hiresmart.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailNotificationServiceTest {
    @Test
    void reportsServiceUnavailableWhenBrevoApiKeyIsMissing() {
        EmailNotificationService service = new EmailNotificationService(new ObjectMapper());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.sendRegistrationOtp("candidate@example.invalid", "Candidate", "123456"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }

    @Test
    void reportsServiceUnavailableWhenBrevoSenderIsMissing() {
        EmailNotificationService service = new EmailNotificationService(new ObjectMapper());
        ReflectionTestUtils.setField(service, "brevoApiKey", "test-key");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.sendRegistrationOtp("candidate@example.invalid", "Candidate", "123456"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }
}
