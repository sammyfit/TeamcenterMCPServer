package com.company.tc.mcp.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "teamcenter")
public record TeamcenterProperties(
        Server server,
        Session session,
        Sso sso
) {
    public record Server(
            @NotBlank String url,
            @NotBlank String protocol,
            @NotBlank String host,
            @Positive int port
    ) {}

    public record Session(
            @Positive int timeoutMinutes,
            @Positive int maxSessions,
            @Positive int cleanupIntervalMinutes
    ) {}

    public record Sso(
            @NotBlank String appId
    ) {}
}
