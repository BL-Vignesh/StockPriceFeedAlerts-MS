package com.portfolio.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.List;

/**
 * Global JWT Authentication Filter.
 *
 * Runs on every request before routing. Whitelisted public paths bypass JWT
 * validation. All other requests must carry a valid "Authorization: Bearer <token>"
 * header. On success the filter injects X-User-Id and X-Username headers so
 * downstream microservices can trust the caller identity without re-validating JWT.
 */
@Component
@Slf4j
public class JwtAuthFilter implements GlobalFilter, Ordered {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    /**
     * Paths that do NOT require a JWT. Matched as startsWith prefix.
     */
    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/actuator",
            "/camunda"
    );

    @Override
    public int getOrder() {
        // Run before routing — highest precedence
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // ── Whitelist check ────────────────────────────────────────────────────
        if (isPublicPath(path)) {
            log.debug("[Gateway] Public path — skipping JWT check: {}", path);
            return chain.filter(exchange);
        }

        // ── Extract Authorization header ───────────────────────────────────────
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("[Gateway] Missing or malformed Authorization header for path: {}", path);
            return respondUnauthorized(exchange, "Missing or invalid Authorization header");
        }

        String token = authHeader.substring(7);

        // ── Validate JWT ───────────────────────────────────────────────────────
        Claims claims;
        try {
            claims = parseClaims(token);
        } catch (ExpiredJwtException e) {
            log.warn("[Gateway] Expired JWT for path: {} — {}", path, e.getMessage());
            return respondUnauthorized(exchange, "JWT token has expired");
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("[Gateway] Invalid JWT for path: {} — {}", path, e.getMessage());
            return respondUnauthorized(exchange, "Invalid JWT token");
        }

        // ── Inject identity headers for downstream services ────────────────────
        String username = claims.getSubject();
        Long userId = claims.get("userId", Long.class);

        log.debug("[Gateway] JWT valid — user={} userId={} → {}", username, userId, path);

        ServerHttpRequest mutatedRequest = request.mutate()
                .header("X-Username", username)
                .header("X-User-Id", userId != null ? String.valueOf(userId) : "")
                .build();

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private boolean isPublicPath(String path) {
        return PUBLIC_PATHS.stream().anyMatch(path::startsWith);
    }

    private Claims parseClaims(String token) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes());
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private Mono<Void> respondUnauthorized(ServerWebExchange exchange, String reason) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().add("Content-Type", "application/json");
        String body = "{\"error\":\"Unauthorized\",\"message\":\"" + reason + "\"}";
        var buffer = response.bufferFactory().wrap(body.getBytes());
        return response.writeWith(Mono.just(buffer));
    }
}
