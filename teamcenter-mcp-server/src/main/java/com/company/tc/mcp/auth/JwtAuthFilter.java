package com.company.tc.mcp.auth;

import com.company.tc.mcp.model.AuthenticatedUser;
import com.company.tc.mcp.model.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            log.debug("No Bearer token found for {} {}", request.getMethod(), request.getRequestURI());
            sendUnauthorized(response, "Missing or invalid Authorization header", request.getRequestURI());
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();

        try {
            AuthenticatedUser user = jwtUtil.validateAndExtract(token);

            // Set ThreadLocal user context
            UserContext.set(user);
            MDC.put("userId", user.userId());

            log.debug("Authenticated user: {}", user.userId());

            // Set Spring Security context
            UsernamePasswordAuthenticationToken authToken =
                    new UsernamePasswordAuthenticationToken(
                            user.userId(),
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_USER"))
                    );
            SecurityContextHolder.getContext().setAuthentication(authToken);

            filterChain.doFilter(request, response);

        } catch (JwtUtil.JwtValidationException e) {
            log.warn("Authentication failed for {} {}: {}",
                    request.getMethod(), request.getRequestURI(), e.getMessage());
            sendUnauthorized(response, e.getMessage(), request.getRequestURI());
        } finally {
            UserContext.clear();
            MDC.remove("userId");
            SecurityContextHolder.clearContext();
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.equals("/actuator/health");
    }

    private void sendUnauthorized(HttpServletResponse response, String message, String path) throws IOException {
        ErrorResponse error = ErrorResponse.of("Unauthorized", message, path);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), error);
    }
}
