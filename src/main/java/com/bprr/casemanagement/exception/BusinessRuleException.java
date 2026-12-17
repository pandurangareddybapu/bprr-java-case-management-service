package com.bprr.casemanagement.exception;

/** A request that is well-formed but breaks a business rule, e.g. assigning a closed case. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
