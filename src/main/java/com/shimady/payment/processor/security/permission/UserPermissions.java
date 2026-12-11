package com.shimady.payment.processor.security.permission;

import org.springframework.security.core.GrantedAuthority;

/**
 * Permissions understood by this application.
 */
public enum UserPermissions implements GrantedAuthority {
    READ_USER_INFO,
    READ_TASK_INFO,
    RESCHEDULE_TASK;

    @Override
    public String getAuthority() {
        return name();
    }
}
