package com.bprr.casemanagement.documents;

import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A configured size limit below the multipart limit is enforced with 413. */
@TestPropertySource(properties = "app.documents.max-size=16B")
class DocumentSizeLimitIntegrationTest extends IntegrationTest {

    @Test
    void filesOverTheLimitAreRefused() throws Exception {
        long caseId = createCase();
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId)
                        .file(new MockMultipartFile("file", "big.txt", "text/plain", "x".repeat(17).getBytes()))
                        .with(alice()))
                .andExpect(status().isContentTooLarge());
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId)
                        .file(new MockMultipartFile("file", "small.txt", "text/plain", "x".repeat(16).getBytes()))
                        .with(alice()))
                .andExpect(status().isCreated());
    }
}
