package com.bprr.casemanagement.documents.api;

public enum DocumentStatus {
    /** Can get new versions. */
    ACTIVE,
    /** Read-only: still downloadable, no new versions. */
    ARCHIVED,
    /** Soft-deleted: hidden and not downloadable; the stored files are kept for audit. */
    DELETED
}
