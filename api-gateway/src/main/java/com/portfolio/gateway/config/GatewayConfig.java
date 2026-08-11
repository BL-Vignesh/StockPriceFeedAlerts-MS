package com.portfolio.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Gateway Route Configuration.
 *
 * Routes are defined programmatically here and supplement (or can fully replace)
 * the routes in application.yaml. The lb:// scheme resolves service names via
 * Eureka for client-side load balancing.
 *
 * Route table:
 *  /api/auth/**        → auth-service       (port 8081)
 *  /api/users/**       → user-service       (port 8082)
 *  /portfolio/**       → portfolio-service  (port 8083)  [note: controller has no /api prefix]
 *  /api/alerts/**      → alert-service      (port 8084)
 *  /api/market/**      → market-data-service(port 8085)
 */
@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()

                // ── Auth Service (/api/auth/**) ────────────────────────────────
                .route("auth-service", r -> r
                        .path("/api/auth/**")
                        .uri("lb://auth-service"))

                // ── User Service (/api/users/**) ───────────────────────────────
                .route("user-service", r -> r
                        .path("/api/users/**")
                        .uri("lb://user-service"))

                // ── Portfolio Service (/portfolio/**, /api/home/**) ────────────
                // Note: PortFolioController uses bare /portfolio/** (no /api prefix)
                .route("portfolio-service-portfolio", r -> r
                        .path("/portfolio/**")
                        .uri("lb://portfolio-service"))

                .route("portfolio-service-home", r -> r
                        .path("/api/home/**")
                        .uri("lb://portfolio-service"))

                // ── Alert Service (/api/alerts/**) ─────────────────────────────
                .route("alert-service", r -> r
                        .path("/api/alerts/**")
                        .uri("lb://alert-service"))

                // ── Market Data Service (/api/market/**) ───────────────────────
                // Also handles SSE streaming (/portfolio/{userId}/stream) and
                // internal publish endpoint (/portfolio/publish, /portfolio/sse/**)
                .route("market-data-service-api", r -> r
                        .path("/api/market/**")
                        .uri("lb://market-data-service"))

                // ── Camunda Workflow Service (/camunda/**) ──────────────────────
                .route("workflow-service", r -> r
                        .path("/camunda/**")
                        .uri("http://workflow-service:8086"))

                .build();
    }

    /**
     * Global CORS configuration — allows the React frontend (localhost:5173 / 3000)
     * to call the gateway without browser CORS errors.
     */
    @Bean
    public CorsWebFilter corsWebFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("http://localhost:3000", "http://localhost:5173", "http://localhost:5174"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Authorization", "X-User-Id", "X-Username"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsWebFilter(source);
    }
}
