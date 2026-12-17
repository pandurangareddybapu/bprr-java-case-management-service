package com.bprr.casemanagement.shared;

/** Typed reference to a case, used in module APIs and events instead of a bare number. */
public record CaseId(long value) {

    public static CaseId of(long value) {
        return new CaseId(value);
    }

    @Override
    public String toString() {
        return Long.toString(value);
    }
}
