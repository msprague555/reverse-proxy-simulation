package com.matthewsprague.gateway.loadbalancer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tracks registered backend instances and their health.
 * Supports round-robin and weighted load balancing strategies.
 */
@Component
public class BackendRegistry {

    private static final Logger log = LoggerFactory.getLogger(BackendRegistry.class);

    public enum Strategy { ROUND_ROBIN, WEIGHTED, RANDOM }

    private volatile Strategy strategy = Strategy.ROUND_ROBIN;

    private final List<BackendInstance> v1Instances = new ArrayList<>();
    private final List<BackendInstance> v2Instances = new ArrayList<>();
    private final AtomicInteger v1Counter = new AtomicInteger(0);
    private final AtomicInteger v2Counter = new AtomicInteger(0);
    private final Random random = new Random();

    // Track requests per instance for stats
    private final Map<String, AtomicInteger> requestCounts = new ConcurrentHashMap<>();

    public BackendRegistry() {
        // Register V1 instances — use Docker service names, not localhost
        v1Instances.add(new BackendInstance("v1-instance-1", "http://v1-instance-1:8081", 1));
        v1Instances.add(new BackendInstance("v1-instance-2", "http://v1-instance-2:8082", 1));
        v1Instances.add(new BackendInstance("v1-instance-3", "http://v1-instance-3:8083", 1));

        // Register V2 instances
        v2Instances.add(new BackendInstance("v2-instance-1", "http://v2-instance-1:8084", 2));
        v2Instances.add(new BackendInstance("v2-instance-2", "http://v2-instance-2:8085", 1));

        // Init counters
        for (BackendInstance i : v1Instances) requestCounts.put(i.getId(), new AtomicInteger(0));
        for (BackendInstance i : v2Instances) requestCounts.put(i.getId(), new AtomicInteger(0));
    }

    public Optional<BackendInstance> selectV1Instance() {
        return select(v1Instances, v1Counter);
    }

    public Optional<BackendInstance> selectV2Instance() {
        return select(v2Instances, v2Counter);
    }

    private Optional<BackendInstance> select(List<BackendInstance> instances, AtomicInteger counter) {
        List<BackendInstance> healthy = instances.stream()
                .filter(BackendInstance::isHealthy)
                .toList();

        if (healthy.isEmpty()) return Optional.empty();

        BackendInstance selected = switch (strategy) {
            case ROUND_ROBIN -> healthy.get(counter.getAndIncrement() % healthy.size());
            case RANDOM      -> healthy.get(random.nextInt(healthy.size()));
            case WEIGHTED    -> selectWeighted(healthy);
        };

        requestCounts.get(selected.getId()).incrementAndGet();
        log.debug("Selected instance {} via {}", selected.getId(), strategy);
        return Optional.of(selected);
    }

    private BackendInstance selectWeighted(List<BackendInstance> instances) {
        int totalWeight = instances.stream().mapToInt(BackendInstance::getWeight).sum();
        int roll = random.nextInt(totalWeight);
        int cumulative = 0;
        for (BackendInstance instance : instances) {
            cumulative += instance.getWeight();
            if (roll < cumulative) return instance;
        }
        return instances.get(0);
    }

    public void markHealthy(String instanceId) {
        findById(instanceId).ifPresent(i -> {
            if (!i.isHealthy()) {
                i.setHealthy(true);
                log.info("Instance {} is back HEALTHY", instanceId);
            }
        });
    }

    public void markUnhealthy(String instanceId) {
        findById(instanceId).ifPresent(i -> {
            if (i.isHealthy()) {
                i.setHealthy(false);
                log.warn("Instance {} marked UNHEALTHY — removed from rotation", instanceId);
            }
        });
    }

    private Optional<BackendInstance> findById(String id) {
        return allInstances().stream().filter(i -> i.getId().equals(id)).findFirst();
    }

    public List<BackendInstance> allInstances() {
        List<BackendInstance> all = new ArrayList<>(v1Instances);
        all.addAll(v2Instances);
        return all;
    }

    public Map<String, Integer> getRequestCounts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        requestCounts.forEach((k, v) -> counts.put(k, v.get()));
        return counts;
    }

    public Strategy getStrategy() { return strategy; }

    public void setStrategy(Strategy strategy) {
        log.info("Load balancing strategy changed to {}", strategy);
        this.strategy = strategy;
    }
}
