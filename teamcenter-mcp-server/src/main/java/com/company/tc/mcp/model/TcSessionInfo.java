package com.company.tc.mcp.model;

import java.time.Instant;

public class TcSessionInfo {

    private final String userId;
    private final Object connection; // Actual type: com.teamcenter.soa.client.Connection
    private final Instant createdAt;
    private volatile Instant lastAccessedAt;

    public TcSessionInfo(String userId, Object connection) {
        this.userId = userId;
        this.connection = connection;
        this.createdAt = Instant.now();
        this.lastAccessedAt = Instant.now();
    }

    public String getUserId() {
        return userId;
    }

    public Object getConnection() {
        return connection;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastAccessedAt() {
        return lastAccessedAt;
    }

    public void touch() {
        this.lastAccessedAt = Instant.now();
    }

    public boolean isExpired(int timeoutMinutes) {
        return Instant.now().isAfter(lastAccessedAt.plusSeconds(timeoutMinutes * 60L));
    }
}
