package com.company.tc.mcp.tc;

import com.company.tc.mcp.config.TeamcenterProperties;
import com.company.tc.mcp.model.TcSessionInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TcSessionManager {

    private static final Logger log = LoggerFactory.getLogger(TcSessionManager.class);

    private final ConcurrentHashMap<String, TcSessionInfo> sessions = new ConcurrentHashMap<>();
    private final TcConnectionManager connectionManager;
    private final TeamcenterProperties tcProperties;

    public TcSessionManager(TcConnectionManager connectionManager,
                            TeamcenterProperties tcProperties) {
        this.connectionManager = connectionManager;
        this.tcProperties = tcProperties;
    }

    /**
     * Returns an existing valid session or creates a new one.
     * Thread-safe: uses ConcurrentHashMap.compute to serialize per-user access.
     */
    public TcSessionInfo getOrCreateSession(String userId, String jwtToken) {
        TcSessionInfo session = sessions.compute(userId, (key, existing) -> {
            // Reuse existing valid session
            if (existing != null && !existing.isExpired(tcProperties.session().timeoutMinutes())) {
                if (connectionManager.isSessionValid(existing.getConnection())) {
                    log.info("Reusing existing Teamcenter session for user: {}", userId);
                    existing.touch();
                    return existing;
                }
                log.warn("Session invalid for user: {}, creating new session", userId);
                safeLogout(existing);
            }

            // Create new session
            return createNewSession(userId, jwtToken);
        });

        if (session == null) {
            throw new TcLoginException("Failed to establish Teamcenter session for user: " + userId);
        }

        return session;
    }

    /**
     * Returns existing session or null if none exists.
     */
    public TcSessionInfo getSession(String userId) {
        TcSessionInfo session = sessions.get(userId);
        if (session != null) {
            if (session.isExpired(tcProperties.session().timeoutMinutes())) {
                log.info("Session expired for user: {}", userId);
                removeSession(userId);
                return null;
            }
            session.touch();
        }
        return session;
    }

    /**
     * Checks if a user has an active session.
     */
    public boolean hasActiveSession(String userId) {
        TcSessionInfo session = sessions.get(userId);
        return session != null
                && !session.isExpired(tcProperties.session().timeoutMinutes())
                && connectionManager.isSessionValid(session.getConnection());
    }

    /**
     * Removes and logs out a user's session.
     */
    public void removeSession(String userId) {
        TcSessionInfo removed = sessions.remove(userId);
        if (removed != null) {
            safeLogout(removed);
            log.info("Removed session for user: {}", userId);
        }
    }

    /**
     * Returns number of active sessions.
     */
    public int getActiveSessionCount() {
        return sessions.size();
    }

    private TcSessionInfo createNewSession(String userId, String jwtToken) {
        if (sessions.size() >= tcProperties.session().maxSessions()) {
            log.error("Maximum session limit ({}) reached, cannot create session for user: {}",
                    tcProperties.session().maxSessions(), userId);
            throw new TcLoginException("Maximum session limit reached");
        }

        log.info("Creating new Teamcenter session for user: {}", userId);
        try {
            return attemptLogin(userId, jwtToken);
        } catch (Exception e) {
            log.warn("First login attempt failed for user: {}, retrying once. Error: {}",
                    userId, e.getMessage());
            try {
                return attemptLogin(userId, jwtToken);
            } catch (Exception retryEx) {
                log.error("Retry login also failed for user: {}", userId, retryEx);
                throw new TcLoginException(
                        "Teamcenter login failed for user: " + userId, retryEx);
            }
        }
    }

    private TcSessionInfo attemptLogin(String userId, String jwtToken) {
        Object connection = connectionManager.createConnection();
        connectionManager.loginWithSso(connection, userId, jwtToken);
        TcSessionInfo session = new TcSessionInfo(userId, connection);
        log.info("Teamcenter session created successfully for user: {}", userId);
        return session;
    }

    private void safeLogout(TcSessionInfo session) {
        try {
            connectionManager.logout(session.getConnection(), session.getUserId());
        } catch (Exception e) {
            log.warn("Error during session logout for user {}: {}",
                    session.getUserId(), e.getMessage());
        }
    }

    /**
     * Periodic cleanup of expired sessions.
     */
    @Scheduled(fixedDelayString = "${teamcenter.session.cleanup-interval-minutes:5}",
               timeUnit = java.util.concurrent.TimeUnit.MINUTES)
    public void cleanupExpiredSessions() {
        int removed = 0;
        for (Map.Entry<String, TcSessionInfo> entry : sessions.entrySet()) {
            if (entry.getValue().isExpired(tcProperties.session().timeoutMinutes())) {
                removeSession(entry.getKey());
                removed++;
            }
        }
        if (removed > 0) {
            log.info("Cleaned up {} expired Teamcenter sessions. Active sessions: {}",
                    removed, sessions.size());
        }
    }
}
