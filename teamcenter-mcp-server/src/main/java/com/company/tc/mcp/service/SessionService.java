package com.company.tc.mcp.service;

import com.company.tc.mcp.auth.UserContext;
import com.company.tc.mcp.model.AuthenticatedUser;
import com.company.tc.mcp.model.TcSessionInfo;
import com.company.tc.mcp.tc.TcSessionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    private final TcSessionManager tcSessionManager;

    public SessionService(TcSessionManager tcSessionManager) {
        this.tcSessionManager = tcSessionManager;
    }

    /**
     * Ensures a Teamcenter session exists for the current user.
     * Uses the JWT token from UserContext for SSO authentication.
     *
     * @return the session info
     */
    public TcSessionInfo ensureSession() {
        AuthenticatedUser user = UserContext.getCurrentUser();
        return tcSessionManager.getOrCreateSession(user.userId(), user.rawToken());
    }

    /**
     * Returns existing session for the current user, or null.
     */
    public TcSessionInfo getCurrentSession() {
        AuthenticatedUser user = UserContext.getCurrentUser();
        return tcSessionManager.getSession(user.userId());
    }

    /**
     * Checks if the current user has an active TC session.
     */
    public boolean hasActiveSession() {
        AuthenticatedUser user = UserContext.getCurrentUser();
        return tcSessionManager.hasActiveSession(user.userId());
    }
}
