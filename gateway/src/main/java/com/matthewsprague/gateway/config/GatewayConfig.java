package com.matthewsprague.gateway.config;

import com.matthewsprague.gateway.loadbalancer.BackendRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Defines all gateway routes programmatically.
 *
 *  /api/v1/** → round-robins across V1 backend instances (8081, 8082, 8083)
 *  /api/v2/** → routes to V2 backend instances (8084, 8085)
 *  /health    → gateway's own health summary
 */
@Configuration
public class GatewayConfig {

    private static final Logger log = LoggerFactory.getLogger(GatewayConfig.class);

    private final BackendRegistry registry;

    public GatewayConfig(BackendRegistry registry) {
        this.registry = registry;
    }

    @Bean
    public RouteLocator routeLocator(RouteLocatorBuilder builder) {
        return builder.routes()

            // ── V1 route ─────────────────────────────────────────────────────
            .route("v1-route", r -> r
                .path("/api/v1/**")
                .filters(f -> f
                    .addRequestHeader("X-Gateway-Version", "1.0")
                    .addRequestHeader("X-Route", "v1")
                    .retry(config -> config.setRetries(2))
                )
                .uri("http://v1-instance-1:8081") // base URI — actual selection done by ProxyRoutingFilter
            )

            // ── V2 route ─────────────────────────────────────────────────────
            .route("v2-route", r -> r
                .path("/api/v2/**")
                .filters(f -> f
                    .addRequestHeader("X-Gateway-Version", "1.0")
                    .addRequestHeader("X-Route", "v2")
                    .retry(config -> config.setRetries(1))
                )
                .uri("http://v2-instance-1:8084")
            )

            .build();
    }

    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
