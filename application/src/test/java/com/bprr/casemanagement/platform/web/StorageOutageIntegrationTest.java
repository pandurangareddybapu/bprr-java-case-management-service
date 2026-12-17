package com.bprr.casemanagement.platform.web;

import com.bprr.casemanagement.documents.infrastructure.storage.DocumentStorageService;
import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.io.InputStream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A storage outage is answered with 503 and Retry-After, and nothing is saved. Runs in its own context. */
@Import(StorageOutageIntegrationTest.BrokenStorage.class)
class StorageOutageIntegrationTest extends IntegrationTest {

    @TestConfiguration
    static class BrokenStorage {
        @Bean
        @Primary
        DocumentStorageService brokenStorage() {
            return new DocumentStorageService() {
                @Override
                public String provider() {
                    return "BROKEN";
                }

                @Override
                public void store(String objectKey, InputStream content, long sizeBytes, String contentType)
                        throws IOException {
                    throw new IOException("connection refused");
                }

                @Override
                public Resource load(String objectKey) throws IOException {
                    throw new IOException("connection refused");
                }

                @Override
                public void delete(String objectKey) {
                }
            };
        }
    }

    @Test
    void uploadsDuringAStorageOutageGet503() throws Exception {
        long caseId = createCase();
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId)
                        .file(new MockMultipartFile("file", "a.txt", "text/plain", "a".getBytes())).with(alice()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(jsonPath("$.title").value("Storage unavailable"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/cases/{id}/documents", caseId).with(admin()))
                .andExpect(jsonPath("$.length()").value(0));
    }
}
