package com.omnissa.access.approval.model;

import jakarta.annotation.Nullable;

/** Result of finding one Access group by its id or its name. */
public record GroupLookup(Status status, @Nullable String id, @Nullable String name) {

    public enum Status {
        FOUND,
        NOT_FOUND,
        /** More than one group has this name; only the id tells them apart. */
        AMBIGUOUS,
        /** No tenant is configured, or Access did not answer. */
        UNREACHABLE
    }

    public static GroupLookup of(Status status) {
        return new GroupLookup(status, null, null);
    }
}
