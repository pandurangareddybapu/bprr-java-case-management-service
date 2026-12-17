package com.bprr.casemanagement.shared;

/** A storage service (disk, S3, MinIO…) could not be reached or failed. Answered with 503 Service Unavailable. */
public class StorageUnavailableException extends RuntimeException {

    public StorageUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
