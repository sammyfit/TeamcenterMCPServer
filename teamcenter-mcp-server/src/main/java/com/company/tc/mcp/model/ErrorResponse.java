package com.company.tc.mcp.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        Instant timestamp,
        String error,
        String message,
        String path
) {
    public static ErrorResponse of(String error, String message, String path) {
        return new ErrorResponse(Instant.now(), error, message, path);
    }
}
