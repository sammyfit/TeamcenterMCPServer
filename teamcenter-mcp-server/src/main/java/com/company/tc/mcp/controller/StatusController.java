package com.company.tc.mcp.controller;

import com.company.tc.mcp.tc.TcSessionManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Authenticated status endpoint showing server and session metrics.
 * The /actuator/health endpoint (unauthenticated) handles basic liveness checks.
 */
@RestController
@RequestMapping("/mcp")
public class StatusController {

    private final TcSessionManager tcSessionManager;
    private final SseController sseController;

    public StatusController(TcSessionManager tcSessionManager, SseController sseController) {
        this.tcSessionManager = tcSessionManager;
        this.sseController = sseController;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "server", "teamcenter-mcp-server",
                "version", "1.0.0",
                "timestamp", Instant.now().toString(),
                "activeTcSessions", tcSessionManager.getActiveSessionCount(),
                "activeSseConnections", sseController.getActiveConnectionCount()
        );
    }
}
