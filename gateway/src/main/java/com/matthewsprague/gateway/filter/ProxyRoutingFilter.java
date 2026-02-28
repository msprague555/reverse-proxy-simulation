package com.matthewsprague.gateway.filter;

import com.matthewsprague.gateway.loadbalancer.BackendInstance;
import com.matthewsprague.gateway.loadbalancer.BackendRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import java.net.URI;
import java.util.Optional;

/**
 * Intercepts every request before it's forwarded and rewrites the URI
 * to point at a load-balanced backend instance chosen by the registry.
 */
@Component
public class ProxyRoutingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(ProxyRoutingFilter.class);

    private final BackendRegistry registry;

    public ProxyRoutingFilter(BackendRegistry registry) {
        this.registry = registry;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();

        Optional<BackendInstance> instanceOpt;
        if (path.startsWith("/api/v1")) {
            instanceOpt = registry.selectV1Instance();
        } else if (path.startsWith("/api/v2")) {
            instanceOpt = registry.selectV2Instance();
        } else {
            return chain.filter(exchange);
        }

        if (instanceOpt.isEmpty()) {
            log.error("No healthy instances available for path {}", path);
            exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
            return exchange.getResponse().setComplete();
        }

        BackendInstance instance = instanceOpt.get();
        exchange.getAttributes().put("routedInstance", instance.getId());

        // Rewrite the request URI to point at the selected backend
        URI newUri = URI.create(instance.getUrl() + path);
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .uri(newUri)
                .header("X-Routed-To", instance.getId())
                .header("X-Instance-Url", instance.getUrl())
                .build();

        log.debug("Routing {} → {}", path, instance.getId());

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 2;
    }
}
