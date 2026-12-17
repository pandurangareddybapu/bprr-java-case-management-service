/**
 * Platform: cross-cutting technical concerns of the deployable application (security, error
 * handling, correlation ids, configuration). Business modules must not depend on it; they use
 * the shared kernel's abstractions (e.g. {@code CurrentUser}) instead.
 */
@ApplicationModule(displayName = "Platform")
package com.bprr.casemanagement.platform;

import org.springframework.modulith.ApplicationModule;
