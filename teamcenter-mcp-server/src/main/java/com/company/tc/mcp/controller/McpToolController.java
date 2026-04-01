package com.company.tc.mcp.controller;

import com.company.tc.mcp.tool.ValidateConnectionTool;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST endpoint to bridge MCP tool invocations.
 *
 * When the MCP Java SDK is fully integrated, tool dispatch will be handled
 * by the SDK's annotation processor. This controller serves as an interim
 * bridge and also exposes tool metadata for MCP tool discovery.
 */
@RestController
@RequestMapping("/mcp/tools")
public class McpToolController {

    private final ValidateConnectionTool validateConnectionTool;

    public McpToolController(ValidateConnectionTool validateConnectionTool) {
        this.validateConnectionTool = validateConnectionTool;
    }

    /**
     * MCP tool listing endpoint.
     * Returns metadata for all registered tools.
     */
    @PostMapping("/list")
    public ResponseEntity<Map<String, Object>> listTools() {
        Map<String, Object> toolDef = Map.of(
                "name", "validateConnection",
                "description", "Validates that the user is authenticated and has an active Teamcenter session",
                "inputSchema", Map.of(
                        "type", "object",
                        "properties", Map.of(),
                        "required", List.of()
                )
        );

        return ResponseEntity.ok(Map.of("tools", List.of(toolDef)));
    }

    /**
     * MCP tool call endpoint.
     * Routes tool invocations to the appropriate handler.
     */
    @PostMapping("/call")
    public ResponseEntity<Map<String, Object>> callTool(@org.springframework.web.bind.annotation.RequestBody Map<String, Object> request) {
        String toolName = (String) request.get("name");

        if ("validateConnection".equals(toolName)) {
            Map<String, Object> result = validateConnectionTool.execute();
            return ResponseEntity.ok(Map.of(
                    "content", List.of(Map.of(
                            "type", "text",
                            "text", result.toString()
                    ))
            ));
        }

        return ResponseEntity.badRequest().body(Map.of(
                "error", "Unknown tool: " + toolName
        ));
    }
}
