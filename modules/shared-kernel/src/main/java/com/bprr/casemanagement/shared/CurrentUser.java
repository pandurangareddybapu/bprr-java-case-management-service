package com.bprr.casemanagement.shared;

/**
 * Who is performing the current operation. Modules depend on this interface only;
 * the application provides the implementation (backed by Spring Security).
 */
public interface CurrentUser {

    /** The identity used for scheduled jobs and other work with no logged-in user. */
    String SYSTEM = "system";

    /** The logged-in username, or {@link #SYSTEM} when there is none. */
    String username();
}
