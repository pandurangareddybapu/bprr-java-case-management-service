package com.bprr.casemanagement.notifications.domain;

public enum DeliveryStatus {
    /** Waiting for its first attempt. */
    PENDING,
    SENT,
    /** The last attempt failed; another one is planned at {@code nextAttemptAt}. */
    FAILED,
    /** Every allowed attempt failed. */
    GAVE_UP
}
