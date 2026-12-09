package com.hiresmart.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApplicationServiceConsentTest {
    @Test
    void rejectsApplicationBeforeLoadingOrSavingDataWithoutResumeSharingConsent() {
        ApplicationService applicationService = new ApplicationService(
                null, null, null, null, null, null, null, null, null);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> applicationService.applyForJob(1L, 2L, 3L, false));

        assertEquals("Consent to share your resume with this recruiter is required.", error.getMessage());
    }
}
