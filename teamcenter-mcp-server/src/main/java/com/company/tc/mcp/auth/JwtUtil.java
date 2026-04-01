package com.company.tc.mcp.auth;

import com.company.tc.mcp.config.AzureAdProperties;
import com.company.tc.mcp.model.AuthenticatedUser;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier;
import com.nimbusds.jose.proc.JWSKeySelector;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTClaimsVerifier;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.MalformedURLException;
import java.net.URI;
import java.text.ParseException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    private final AzureAdProperties azureAdProperties;
    private ConfigurableJWTProcessor<SecurityContext> jwtProcessor;

    public JwtUtil(AzureAdProperties azureAdProperties) {
        this.azureAdProperties = azureAdProperties;
    }

    @PostConstruct
    void init() throws MalformedURLException {
        jwtProcessor = new DefaultJWTProcessor<>();

        // Accept standard JWT type headers
        jwtProcessor.setJWSTypeVerifier(
                new DefaultJOSEObjectTypeVerifier<>(
                        com.nimbusds.jose.JOSEObjectType.JWT,
                        null // also allow missing "typ"
                ));

        // JWKS source with caching and rate-limiting for key refresh
        JWKSource<SecurityContext> jwkSource = JWKSourceBuilder
                .create(URI.create(azureAdProperties.jwksUrl()).toURL())
                .cache(Duration.ofMinutes(60), Duration.ofMinutes(5))
                .rateLimited(Duration.ofSeconds(30))
                .build();

        JWSKeySelector<SecurityContext> keySelector =
                new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource);
        jwtProcessor.setJWSKeySelector(keySelector);

        // Claims validation: issuer, audience, required claims
        Set<String> requiredClaims = new HashSet<>(
                Arrays.asList("sub", "iss", "aud", "exp", "iat"));

        JWTClaimsSet exactMatchClaims = new JWTClaimsSet.Builder()
                .issuer(azureAdProperties.issuer())
                .audience(azureAdProperties.clientId())
                .build();

        DefaultJWTClaimsVerifier<SecurityContext> claimsVerifier =
                new DefaultJWTClaimsVerifier<>(exactMatchClaims, requiredClaims);
        claimsVerifier.setMaxClockSkew(azureAdProperties.clockSkewSeconds());

        jwtProcessor.setJWTClaimsVerifier(claimsVerifier);

        log.info("JWT processor initialized with JWKS URL: {}", azureAdProperties.jwksUrl());
    }

    /**
     * Validates the JWT token and extracts the authenticated user.
     *
     * @param token raw JWT string (without "Bearer " prefix)
     * @return AuthenticatedUser extracted from valid token
     * @throws JwtValidationException if token is invalid
     */
    public AuthenticatedUser validateAndExtract(String token) {
        try {
            JWTClaimsSet claims = jwtProcessor.process(token, null);

            String userId = claims.getStringClaim("preferred_username");
            if (userId == null || userId.isBlank()) {
                // Fallback to "upn" or "sub"
                userId = claims.getStringClaim("upn");
                if (userId == null || userId.isBlank()) {
                    userId = claims.getSubject();
                }
            }

            String displayName = claims.getStringClaim("name");
            if (displayName == null) {
                displayName = userId;
            }

            return new AuthenticatedUser(
                    userId,
                    displayName,
                    token,
                    claims.getExpirationTime().toInstant()
            );

        } catch (ParseException e) {
            log.warn("JWT parse error: {}", e.getMessage());
            throw new JwtValidationException("Malformed JWT token", e);
        } catch (BadJOSEException e) {
            log.warn("JWT validation failed: {}", e.getMessage());
            throw new JwtValidationException("JWT validation failed: " + e.getMessage(), e);
        } catch (JOSEException e) {
            log.error("JWT processing error: {}", e.getMessage());
            throw new JwtValidationException("JWT processing error", e);
        }
    }

    public static class JwtValidationException extends RuntimeException {
        public JwtValidationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
