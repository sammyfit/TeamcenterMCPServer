package com.company.tc.mcp.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "azure.ad")
public record AzureAdProperties(
        @NotBlank String tenantId,
        @NotBlank String clientId,
        @NotBlank String jwksUrl,
        @NotBlank String issuer,
        @Positive int clockSkewSeconds
) {}
