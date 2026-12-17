package com.bprr.casemanagement.notifications.domain;

/** Who a trigger notifies, besides any users named on the trigger itself. */
public enum RecipientRule {
    /** The case's (or task's) assignee after the change. */
    ASSIGNEE,
    /** The assignee before a reassignment. */
    PREVIOUS_ASSIGNEE,
    /** The users in {@code app.escalation.notify-users}. */
    ESCALATION_CONTACTS,
    /** The users named on the SLA escalation level that was reached. */
    LEVEL_USERS
}
