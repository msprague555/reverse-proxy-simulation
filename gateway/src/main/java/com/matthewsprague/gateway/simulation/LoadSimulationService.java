package com.matthewsprague.gateway.simulation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.time.Duration;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Simulates realistic load against the gateway to demonstrate
 * routing, load balancing, and circuit breaker behaviour.
 *
 * Can be toggled on/off and switched between load profiles via the admin API.
 */
@Service
public class LoadSimulationService {

    private static final Logger log = LoggerFactory.getLogger(LoadSimulationService.class);

    private final WebClient webClient;
    private final AtomicBoolean enabled = new AtomicBoolean(true);
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong totalErrors = new AtomicLong(0);
    private volatile String profile = "NORMAL"; // NORMAL | BURST | SLOW
    private final Random random = new Random();

    private static final String GATEWAY = "http://gateway:8080";

    private static final List<String> V1_ENDPOINTS = List.of(
            "/api/v1/data",
            "/api/v1/data?slow=false",
            "/api/v1/orders/123",
            "/api/v1/orders/456",
            "/api/v1/stats"
    );

    private static final List<String> V2_ENDPOINTS = List.of(
            "/api/v2/data",
            "/api/v2/orders/789",
            "/api/v2/stats"
    );

    public LoadSimulationService(WebClient.Builder builder) {
        this.webClient = builder.baseUrl(GATEWAY).build();
    }

    @Scheduled(fixedRateString = "${gateway.simulation.interval-ms:2000}")
    public void simulate() {
        if (!enabled.get()) return;

        int concurrency = switch (profile) {
            case "BURST"  -> 20;
            case "SLOW"   -> 1;
            default       -> 5;
        };

        Flux.range(0, concurrency)
                .flatMap(i -> fireRequest())
                .subscribe();
    }

    private Mono<Void> fireRequest() {
        // 70% V1, 30% V2
        boolean useV1 = random.nextDouble() < 0.7;
        List<String> endpoints = useV1 ? V1_ENDPOINTS : V2_ENDPOINTS;
        String path = endpoints.get(random.nextInt(endpoints.size()));

        return webClient.get()
                .uri(path)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(5))
                .doOnSuccess(r -> {
                    totalRequests.incrementAndGet();
                    log.debug("Simulated request OK: {}", path);
                })
                .doOnError(e -> {
                    totalRequests.incrementAndGet();
                    totalErrors.incrementAndGet();
                    log.debug("Simulated request FAILED: {} — {}", path, e.getMessage());
                })
                .onErrorResume(e -> Mono.empty())
                .then();
    }

    public void setEnabled(boolean enabled) {
        this.enabled.set(enabled);
        log.info("Load simulation {}", enabled ? "ENABLED" : "DISABLED");
    }

    public void setProfile(String profile) {
        this.profile = profile.toUpperCase();
        log.info("Load simulation profile changed to {}", this.profile);
    }

    public boolean isEnabled() { return enabled.get(); }
    public String getProfile() { return profile; }
    public long getTotalRequests() { return totalRequests.get(); }
    public long getTotalErrors() { return totalErrors.get(); }
}
