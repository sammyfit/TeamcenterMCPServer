package com.company.tc.mcp.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "mcp.sse")
public record McpSseProperties(
        @Positive int timeoutSeconds,
        @Positive int heartbeatIntervalSeconds
) {}
