package com.bprr.casemanagement.documents.infrastructure.storage;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;

/**
 * Where document files are kept; the database only holds their metadata and object key.
 * Chosen by {@code app.storage.provider}: {@link LocalDocumentStorageService},
 * {@link S3DocumentStorageService} or {@link MinioDocumentStorageService}.
 */
public interface DocumentStorageService {

    /** LOCAL, S3 or MINIO: stored with each version, so files stay findable if the provider changes. */
    String provider();

    void store(String objectKey, InputStream content, long sizeBytes, String contentType) throws IOException;

    /** @throws java.io.FileNotFoundException when no object has the key */
    Resource load(String objectKey) throws IOException;

    void delete(String objectKey) throws IOException;
}
