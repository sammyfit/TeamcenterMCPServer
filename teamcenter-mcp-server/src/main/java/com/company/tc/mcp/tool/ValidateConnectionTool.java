package com.company.tc.mcp.tool;

import com.company.tc.mcp.auth.UserContext;
import com.company.tc.mcp.model.AuthenticatedUser;
import com.company.tc.mcp.model.TcSessionInfo;
import com.company.tc.mcp.service.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MCP Tool: validateConnection
 *
 * Verifies that the current user is authenticated and has an active
 * Teamcenter session. Does NOT fetch any data from Teamcenter.
 *
 * When the MCP Java SDK annotation-based tools are integrated, annotate this class:
 *
 * <pre>{@code
 * @McpTool(name = "validateConnection",
 *          description = "Validates that the user is authenticated and has an active Teamcenter session")
 * }</pre>
 *
 * And the execute method:
 *
 * <pre>{@code
 * @McpToolMethod
 * public Map<String, Object> execute() { ... }
 * }</pre>
 */
@Component
public class ValidateConnectionTool {

    private static final Logger log = LoggerFactory.getLogger(ValidateConnectionTool.class);

    private final SessionService sessionService;

    public ValidateConnectionTool(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    /**
     * Executes the validateConnection tool.
     *
     * @return status response indicating authentication and session state
     */
    public Map<String, Object> execute() {
        AuthenticatedUser user = UserContext.getCurrentUser();
        String userId = user.userId();

        log.info("validateConnection invoked by user: {}", userId);

        Map<String, Object> result = new LinkedHashMap<>();

        try {
            TcSessionInfo session = sessionService.getCurrentSession();

            if (session != null) {
                result.put("status", "connected");
                result.put("user", userId);
                result.put("sessionCreatedAt", session.getCreatedAt().toString());
                result.put("sessionLastAccessed", session.getLastAccessedAt().toString());
                log.info("validateConnection: user {} has active session", userId);
            } else {
                // Attempt to establish session
                session = sessionService.ensureSession();
                result.put("status", "connected");
                result.put("user", userId);
                result.put("sessionCreatedAt", session.getCreatedAt().toString());
                result.put("message", "New session established");
                log.info("validateConnection: new session created for user {}", userId);
            }
        } catch (Exception e) {
            log.error("validateConnection failed for user {}: {}", userId, e.getMessage());
            result.put("status", "error");
            result.put("user", userId);
            result.put("message", "Failed to establish Teamcenter session: " + e.getMessage());
        }

        return result;
    }
}
