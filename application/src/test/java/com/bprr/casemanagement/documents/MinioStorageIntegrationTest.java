package com.bprr.casemanagement.documents;

import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Stores and reads documents in a real MinIO (S3 protocol) in Docker.
 * Skipped automatically where Docker is not available; runs in CI.
 */
@Testcontainers(disabledWithoutDocker = true)
class MinioStorageIntegrationTest extends IntegrationTest {

    @Container
    static MinIOContainer minio = new MinIOContainer("minio/minio:RELEASE.2025-04-22T22-12-26Z");

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.provider", () -> "minio");
        registry.add("app.storage.s3.endpoint", minio::getS3URL);
        registry.add("app.storage.s3.access-key", minio::getUserName);
        registry.add("app.storage.s3.secret-key", minio::getPassword);
        registry.add("app.storage.s3.bucket", () -> "test-documents");
        registry.add("app.storage.s3.path-style-access", () -> "true");
        registry.add("app.storage.s3.create-bucket", () -> "true");
    }

    @Test
    void uploadsAndDownloadsThroughMinio() throws Exception {
        long caseId = createCase();
        var result = mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId)
                        .file(new MockMultipartFile("file", "minio.txt", "text/plain", "stored in minio".getBytes()))
                        .with(alice()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.storageProvider").value("MINIO"))
                .andReturn();
        long doc = idOf(result.getResponse().getContentAsString());

        mvc.perform(get("/api/v1/documents/{id}/download", doc).with(viewer()))
                .andExpect(status().isOk())
                .andExpect(content().string("stored in minio"));
    }
}
