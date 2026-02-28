package com.matthewsprague.backend.controller;

import com.matthewsprague.backend.model.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

/**
 * V2 API - simulates a newer backend with enriched responses.
 */
@RestController
@RequestMapping("/api/v2")
public class BackendV2Controller {

    private static final Logger log = LoggerFactory.getLogger(BackendV2Controller.class);
    private static final Random random = new Random();
    private final AtomicLong requestCount = new AtomicLong(0);

    @Value("${server.port}")
    private int port;

    @Value("${backend.instance-id:unknown}")
    private String instanceId;

    @GetMapping("/data")
    public ApiResponse getData() throws InterruptedException {
        long start = System.currentTimeMillis();
        long count = requestCount.incrementAndGet();
        int delay = 5 + random.nextInt(20); // V2 is faster
        Thread.sleep(delay);

        log.info("[V2][{}] Handling request #{} ({}ms delay)", instanceId, count, delay);

        return new ApiResponse(instanceId, "v2", "Enhanced response from V2 backend", System.currentTimeMillis() - start);
    }

    @GetMapping("/orders/{id}")
    public Map<String, Object> getOrder(@PathVariable String id) throws InterruptedException {
        Thread.sleep(5 + random.nextInt(15));
        log.info("[V2][{}] Fetching order {}", instanceId, id);
        return Map.of(
            "orderId", id,
            "status", "COMPLETED",
            "instance", instanceId,
            "version", "v2",
            "enriched", true,
            "metadata", Map.of("region", "us-east-1", "tier", "premium")
        );
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        return Map.of(
            "instanceId", instanceId,
            "version", "v2",
            "requestsHandled", requestCount.get(),
            "port", port,
            "features", new String[]{"enriched-responses", "faster-processing", "metadata"}
        );
    }
}
