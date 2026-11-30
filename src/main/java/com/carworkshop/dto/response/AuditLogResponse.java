package com.carworkshop.dto.response;

import java.util.List;

/**
 * A page of the audit log, newest first. {@code totalMatches} counts every entry that matches the filters;
 * {@code entries} holds at most {@code limit} of them.
 */
public record AuditLogResponse(
        long totalMatches,
        int limit,
        List<AuditEntryResponse> entries
) {
}
