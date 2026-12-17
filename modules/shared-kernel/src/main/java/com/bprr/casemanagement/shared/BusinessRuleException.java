package com.bprr.casemanagement.shared;

import java.util.Map;

/**
 * A request that is well-formed but breaks a business rule, e.g. assigning a closed case.
 * Returned to clients as {@code 409 Conflict}. Modules may subclass it to give a specific
 * title and extra details (which become fields of the error response).
 */
public class BusinessRuleException extends RuntimeException {

    public static final String DEFAULT_TITLE = "Business rule violated";

    private final String title;
    private final Map<String, Object> details;

    public BusinessRuleException(String message) {
        this(DEFAULT_TITLE, message, Map.of());
    }

    protected BusinessRuleException(String title, String message, Map<String, Object> details) {
        super(message);
        this.title = title;
        this.details = Map.copyOf(details);
    }

    public String getTitle() {
        return title;
    }

    public Map<String, Object> getDetails() {
        return details;
    }
}
