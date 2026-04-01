package com.company.tc.mcp.controller;

import com.company.tc.mcp.auth.UserContext;
import com.company.tc.mcp.config.McpSseProperties;
import com.company.tc.mcp.model.AuthenticatedUser;
import com.company.tc.mcp.service.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/mcp")
public class SseController {

    private static final Logger log = LoggerFactory.getLogger(SseController.class);

    private final McpSseProperties sseProperties;
    private final SessionService sessionService;
    private final ConcurrentHashMap<String, SseEmitter> activeEmitters = new ConcurrentHashMap<>();

    public SseController(McpSseProperties sseProperties, SessionService sessionService) {
        this.sseProperties = sseProperties;
        this.sessionService = sessionService;
    }

    @GetMapping(value = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connect() {
        AuthenticatedUser user = UserContext.getCurrentUser();
        String userId = user.userId();

        log.info("SSE connection request from user: {}", userId);

        // Ensure Teamcenter session is established
        sessionService.ensureSession();

        long timeoutMs = sseProperties.timeoutSeconds() * 1000L;
        SseEmitter emitter = new SseEmitter(timeoutMs);

        // Close any existing emitter for this user
        SseEmitter existing = activeEmitters.put(userId, emitter);
        if (existing != null) {
            log.info("Replacing existing SSE connection for user: {}", userId);
            existing.complete();
        }

        emitter.onCompletion(() -> {
            log.info("SSE connection completed for user: {}", userId);
            activeEmitters.remove(userId, emitter);
        });

        emitter.onTimeout(() -> {
            log.info("SSE connection timed out for user: {}", userId);
            activeEmitters.remove(userId, emitter);
            emitter.complete();
        });

        emitter.onError(ex -> {
            log.warn("SSE connection error for user {}: {}", userId, ex.getMessage());
            activeEmitters.remove(userId, emitter);
        });

        // Send initial connection event
        try {
            emitter.send(SseEmitter.event()
                    .name("connection")
                    .data(Map.of(
                            "status", "connected",
                            "user", userId,
                            "serverInfo", Map.of(
                                    "name", "teamcenter-mcp-server",
                                    "version", "1.0.0"
                            )
                    )));
        } catch (IOException e) {
            log.error("Failed to send initial SSE event to user: {}", userId, e);
            activeEmitters.remove(userId, emitter);
            emitter.completeWithError(e);
        }

        log.info("SSE connection established for user: {}. Active connections: {}",
                userId, activeEmitters.size());

        return emitter;
    }

    /**
     * Sends an event to a specific user's SSE connection.
     * Used internally by MCP tool handlers to push responses.
     */
    public void sendEvent(String userId, String eventName, Object data) {
        SseEmitter emitter = activeEmitters.get(userId);
        if (emitter == null) {
            log.warn("No active SSE connection for user: {}", userId);
            return;
        }

        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data));
        } catch (IOException e) {
            log.error("Failed to send SSE event '{}' to user: {}", eventName, userId, e);
            activeEmitters.remove(userId, emitter);
            emitter.completeWithError(e);
        }
    }

    public int getActiveConnectionCount() {
        return activeEmitters.size();
    }
}
