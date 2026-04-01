package com.company.tc.mcp.model;

import java.time.Instant;

public record AuthenticatedUser(
        String userId,
        String displayName,
        String rawToken,
        Instant tokenExpiry
) {
    public boolean isTokenExpired() {
        return Instant.now().isAfter(tokenExpiry);
    }
}
