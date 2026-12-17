package com.bprr.casemanagement.shared;

/** The user is logged in but not allowed to do this particular thing. Returned as {@code 403 Forbidden}. */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
