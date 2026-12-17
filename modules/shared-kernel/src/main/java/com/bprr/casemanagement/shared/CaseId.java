package com.bprr.casemanagement.shared;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Typed reference to a case, used in module APIs and events instead of a bare number.
 * In JSON it is the plain number.
 */
public record CaseId(@JsonValue long value) {

    @JsonCreator
    public static CaseId of(long value) {
        return new CaseId(value);
    }

    @Override
    public String toString() {
        return Long.toString(value);
    }
}
