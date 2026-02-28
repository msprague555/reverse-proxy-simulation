package com.matthewsprague.backend.controller;

import com.matthewsprague.backend.model.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/v1")
public class BackendV1Controller {

    private static final Logger log = LoggerFactory.getLogger(BackendV1Controller.class);
    private static final Random random = new Random();
    private final AtomicLong requestCount = new AtomicLong(0);

    @Value("${server.port}")
    private int port;

    @Value("${backend.instance-id:unknown}")
    private String instanceId;

    @GetMapping("/data")
    public ApiResponse getData(@RequestParam(defaultValue = "false") boolean slow) throws InterruptedException {
        long start = System.currentTimeMillis();
        long count = requestCount.incrementAndGet();

        // Simulate occasional slow response
        int delay = slow ? 500 + random.nextInt(500) : 10 + random.nextInt(40);
        Thread.sleep(delay);

        log.info("[V1][{}] Handling request #{} ({}ms delay)", instanceId, count, delay);

        return new ApiResponse(instanceId, "v1", "Response from V1 backend", System.currentTimeMillis() - start);
    }

    @GetMapping("/orders/{id}")
    public Map<String, Object> getOrder(@PathVariable String id) throws InterruptedException {
        Thread.sleep(10 + random.nextInt(30));
        log.info("[V1][{}] Fetching order {}", instanceId, id);
        return Map.of(
            "orderId", id,
            "status", "COMPLETED",
            "instance", instanceId,
            "version", "v1"
        );
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        return Map.of(
            "instanceId", instanceId,
            "version", "v1",
            "requestsHandled", requestCount.get(),
            "port", port
        );
    }
}
