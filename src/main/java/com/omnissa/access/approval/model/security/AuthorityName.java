package com.omnissa.access.approval.model.security;

import java.util.Locale;

public enum AuthorityName {
    /** Users, rules, tenant config, log bundle — plus everything below. */
    ROLE_ADMIN,
    /** Decide requests: approve, reject, revoke, block, allow re-request. */
    ROLE_APPROVER,
    /** Read the queue, audit trail and statistics. Changes nothing. */
    ROLE_VIEWER,
    /** Audit trail and CSV export only — no live queue, no decisions. */
    ROLE_AUDITOR,
    /**
     * Legacy. Predates the role model and was never enforced; treated as
     * equivalent to {@link #ROLE_VIEWER}. Retained so existing USER_AUTHORITY
     * rows still deserialize.
     */
    ROLE_USER;

    /** {@code ROLE_APPROVER} as people read it: "Approver". An unknown value comes back as it is. */
    public static String label(String authority) {
        try {
            AuthorityName role = valueOf(authority.trim().toUpperCase(Locale.ROOT));
            String name = (role == ROLE_USER ? ROLE_VIEWER : role).name().substring("ROLE_".length());
            return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return authority;
        }
    }
}
