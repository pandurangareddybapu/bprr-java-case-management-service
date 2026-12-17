package com.bprr.casemanagement.platform.security;

/** Application roles. In Keycloak these are realm roles with the same names. */
public final class Roles {

    public static final String ADMIN = "ADMIN";
    public static final String SUPERVISOR = "SUPERVISOR";
    public static final String CASE_WORKER = "CASE_WORKER";
    public static final String VIEWER = "VIEWER";

    private Roles() {
    }
}
