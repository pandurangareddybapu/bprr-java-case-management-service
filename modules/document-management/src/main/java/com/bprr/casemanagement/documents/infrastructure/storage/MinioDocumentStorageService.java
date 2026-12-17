package com.bprr.casemanagement.documents.infrastructure.storage;

import software.amazon.awssdk.services.s3.S3Client;

/**
 * Keeps files in MinIO. MinIO speaks the S3 protocol, so this is the S3 storage with a custom endpoint
 * and path-style access; no separate MinIO SDK is needed.
 */
public class MinioDocumentStorageService extends S3DocumentStorageService {

    public MinioDocumentStorageService(S3Client s3, String bucket) {
        super(s3, bucket);
    }

    @Override
    public String provider() {
        return "MINIO";
    }
}
