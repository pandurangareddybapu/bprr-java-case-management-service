/**
 * Shared kernel: only genuinely shared abstractions (audit base class, current user,
 * shared exceptions, paging). Open to every module. Keep it small.
 */
@ApplicationModule(displayName = "Shared Kernel", type = ApplicationModule.Type.OPEN)
package com.bprr.casemanagement.shared;

import org.springframework.modulith.ApplicationModule;
