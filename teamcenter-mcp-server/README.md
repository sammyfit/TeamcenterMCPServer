# Teamcenter MCP Server

A Spring Boot MCP (Model Context Protocol) server that integrates Microsoft Copilot with Siemens Teamcenter via SSE transport, using Azure AD JWT-based SSO authentication.

## Architecture

```
Microsoft Copilot → SSE (GET /mcp/sse) → MCP Server → Teamcenter (SSO Login)
                                              ↓
                                    Azure AD JWT Validation
                                    (JWKS cached, RS256)
```

## Project Structure

```
com.company.tc.mcp/
├── TeamcenterMcpServerApplication.java   # Entry point
├── config/
│   ├── AzureAdProperties.java            # Azure AD config binding
│   ├── TeamcenterProperties.java         # TC server config binding
│   ├── McpSseProperties.java             # SSE timeout config
│   └── SecurityConfig.java               # Spring Security (stateless JWT)
├── auth/
│   ├── JwtUtil.java                      # JWT validation with JWKS caching
│   ├── JwtAuthFilter.java                # OncePerRequestFilter for Bearer tokens
│   └── UserContext.java                  # ThreadLocal<AuthenticatedUser>
├── model/
│   ├── AuthenticatedUser.java            # Immutable user record from JWT
│   ├── TcSessionInfo.java                # Per-user TC session wrapper
│   └── ErrorResponse.java               # Standardized error format
├── tc/
│   ├── TcConnectionManager.java          # SOA connection + SSO login
│   ├── TcSessionManager.java            # Per-user session cache (ConcurrentHashMap)
│   └── TcLoginException.java            # TC-specific exception
├── service/
│   └── SessionService.java              # Coordinates auth + TC session
├── controller/
│   ├── SseController.java               # GET /mcp/sse endpoint
│   ├── McpToolController.java           # MCP tool list/call bridge
│   ├── StatusController.java            # Authenticated /mcp/status
│   └── GlobalExceptionHandler.java      # Centralized error handling
└── tool/
    └── ValidateConnectionTool.java       # Placeholder MCP tool
```

## Prerequisites

- Java 17+
- Maven 3.8+
- Azure AD tenant with a registered application
- Teamcenter SOA client JARs (installed in your Maven repository)

## Configuration

Set environment variables or edit `application.yml`:

```bash
export AZURE_TENANT_ID=your-azure-tenant-id
export AZURE_CLIENT_ID=your-azure-client-id
export TC_SERVER_URL=https://teamcenter.yourcompany.com
export TC_SERVER_HOST=teamcenter.yourcompany.com
export TC_SERVER_PORT=443
export TC_SSO_APP_ID=MCP_Server
```

## Teamcenter SOA Integration

Before building, install your Teamcenter SOA client JARs and uncomment the dependencies in `pom.xml`:

```xml
<dependency>
    <groupId>com.teamcenter</groupId>
    <artifactId>TcSOAClient</artifactId>
    <version>14.x</version>
</dependency>
<dependency>
    <groupId>com.teamcenter</groupId>
    <artifactId>TcSOAStrongModel</artifactId>
    <version>14.x</version>
</dependency>
```

Then implement the placeholder methods in `TcConnectionManager.java`:
1. `createConnection()` — instantiate `com.teamcenter.soa.client.Connection`
2. `loginWithSso()` — call `SessionService.loginSSO()` with the JWT/SAML token
3. `logout()` — call `SessionService.logout()`
4. `isSessionValid()` — call `SessionService.getTCSessionInfo()`

## Build & Run

```bash
# Build
mvn clean package -DskipTests

# Run
java -jar target/teamcenter-mcp-server-1.0.0-SNAPSHOT.jar

# Or with Maven
mvn spring-boot:run
```

## Sample Requests

### Health Check (unauthenticated)
```bash
curl http://localhost:8080/actuator/health
```

### SSE Connection
```bash
curl -N -H "Authorization: Bearer <AZURE_AD_JWT_TOKEN>" \
     -H "Accept: text/event-stream" \
     http://localhost:8080/mcp/sse
```

### Server Status (authenticated)
```bash
curl -H "Authorization: Bearer <AZURE_AD_JWT_TOKEN>" \
     http://localhost:8080/mcp/status
```

### List MCP Tools
```bash
curl -X POST \
     -H "Authorization: Bearer <AZURE_AD_JWT_TOKEN>" \
     -H "Content-Type: application/json" \
     http://localhost:8080/mcp/tools/list
```

### Call validateConnection Tool
```bash
curl -X POST \
     -H "Authorization: Bearer <AZURE_AD_JWT_TOKEN>" \
     -H "Content-Type: application/json" \
     -d '{"name": "validateConnection", "arguments": {}}' \
     http://localhost:8080/mcp/tools/call
```

## Session Management

- Sessions are stored per-user in a `ConcurrentHashMap`
- Automatic expiry cleanup runs every 5 minutes (configurable)
- Maximum concurrent sessions is capped (default: 100)
- Failed logins retry once automatically
- Thread-safe: concurrent requests for the same user are serialized via `compute()`

## Security

- All endpoints require a valid Azure AD JWT (except `/actuator/health`)
- JWT validated via JWKS with cached keys and clock skew tolerance
- Stateless — no server-side HTTP sessions
- Sensitive tokens are never logged
- ThreadLocal user context is always cleaned up in a `finally` block

## Adding New MCP Tools

1. Create a new class in `com.company.tc.mcp.tool`
2. Inject `SessionService` for TC session access
3. Use `UserContext.getCurrentUser()` for the authenticated user
4. Register the tool in `McpToolController` (or via MCP SDK annotations when available)
