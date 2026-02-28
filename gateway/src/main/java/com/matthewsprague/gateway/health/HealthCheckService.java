package com.matthewsprague.gateway.health;

import com.matthewsprague.gateway.loadbalancer.BackendInstance;
import com.matthewsprague.gateway.loadbalancer.BackendRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Periodically pings each backend's /actuator/health endpoint.
 * Marks instances healthy or unhealthy in the registry accordingly.
 */
@Service
public class HealthCheckService {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckService.class);

    private final BackendRegistry registry;
    private final WebClient webClient;

    public HealthCheckService(BackendRegistry registry, WebClient.Builder webClientBuilder) {
        this.registry = registry;
        this.webClient = webClientBuilder.build();
    }

    @Scheduled(fixedRateString = "${gateway.health-check.interval-ms:5000}")
    public void checkAll() {
        Flux.fromIterable(registry.allInstances())
                .flatMap(this::checkInstance)
                .subscribe();
    }

    private Mono<Void> checkInstance(BackendInstance instance) {
        long start = System.currentTimeMillis();
        String healthUrl = instance.getUrl() + "/actuator/health";

        return webClient.get()
                .uri(healthUrl)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(3))
                .doOnSuccess(body -> {
                    long elapsed = System.currentTimeMillis() - start;
                    instance.setResponseTimeMs(elapsed);
                    instance.setLastChecked(System.currentTimeMillis());
                    registry.markHealthy(instance.getId());
                    log.debug("Health check OK: {} ({}ms)", instance.getId(), elapsed);
                })
                .doOnError(ex -> {
                    instance.setLastChecked(System.currentTimeMillis());
                    registry.markUnhealthy(instance.getId());
                    log.warn("Health check FAILED: {} — {}", instance.getId(), ex.getMessage());
                })
                .onErrorResume(ex -> Mono.empty())
                .then();
    }
}
