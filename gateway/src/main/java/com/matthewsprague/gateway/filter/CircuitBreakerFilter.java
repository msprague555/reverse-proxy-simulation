package com.matthewsprague.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class CircuitBreakerFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(CircuitBreakerFilter.class);
    private static final int FAILURE_THRESHOLD = 5;
    private static final long RESET_TIMEOUT_MS = 15_000;

    private final ConcurrentHashMap<String, AtomicInteger> failureCounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> openedAt = new ConcurrentHashMap<>();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String route = getRoute(exchange);

        // Check if circuit is open
        if (isOpen(route)) {
            log.warn("[CircuitBreaker] OPEN for route {} — returning fallback", route);
            return fallbackResponse(exchange, route);
        }

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            int status = exchange.getResponse().getStatusCode() != null
                    ? exchange.getResponse().getStatusCode().value() : 0;

            if (status >= 500 || status == 0) {
                int failures = failureCounts
                        .computeIfAbsent(route, k -> new AtomicInteger(0))
                        .incrementAndGet();

                if (failures >= FAILURE_THRESHOLD) {
                    openedAt.put(route, System.currentTimeMillis());
                    log.warn("[CircuitBreaker] OPENED for route {} after {} failures", route, failures);
                }
            } else {
                failureCounts.getOrDefault(route, new AtomicInteger(0)).set(0);
            }
        }));
    }

    private boolean isOpen(String route) {
        Long opened = openedAt.get(route);
        if (opened == null) return false;

        if (System.currentTimeMillis() - opened > RESET_TIMEOUT_MS) {
            log.info("[CircuitBreaker] HALF-OPEN for route {} — allowing probe request", route);
            openedAt.remove(route);
            failureCounts.getOrDefault(route, new AtomicInteger(0)).set(0);
            return false;
        }
        return true;
    }

    private Mono<Void> fallbackResponse(ServerWebExchange exchange, String route) {
        exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = """
                {"error":"Circuit breaker OPEN","route":"%s","message":"Backend unavailable. Please retry shortly."}
                """.formatted(route);
        DataBuffer buffer = exchange.getResponse().bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private String getRoute(ServerWebExchange exchange) {
        String path = exchange.getRequest().getPath().value();
        if (path.startsWith("/api/v1")) return "v1";
        if (path.startsWith("/api/v2")) return "v2";
        return "unknown";
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
