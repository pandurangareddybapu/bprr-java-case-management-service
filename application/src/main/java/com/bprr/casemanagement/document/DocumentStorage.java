package com.bprr.casemanagement.document;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;

/**
 * Where document bytes are kept. The database only stores metadata and the storage key.
 * {@link FileSystemDocumentStorage} is the default; an S3/MinIO implementation can replace it
 * without changing anything else.
 */
public interface DocumentStorage {

    /** Stores the content under a new unique key and returns it with the size and SHA-256 checksum. */
    StoredObject store(String keyPrefix, InputStream content) throws IOException;

    Resource load(String key);

    void delete(String key) throws IOException;

    record StoredObject(String key, long sizeBytes, String sha256) {
    }
}
