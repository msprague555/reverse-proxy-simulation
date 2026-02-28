package com.matthewsprague.gateway.config;

import com.matthewsprague.gateway.health.HealthCheckService;
import com.matthewsprague.gateway.loadbalancer.BackendInstance;
import com.matthewsprague.gateway.loadbalancer.BackendRegistry;
import com.matthewsprague.gateway.simulation.LoadSimulationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin API for controlling the gateway during a demo.
 *
 * GET  /admin/status                  — overall gateway status
 * GET  /admin/instances               — all backend instances and health
 * POST /admin/instances/{id}/down     — manually mark an instance unhealthy
 * POST /admin/instances/{id}/up       — manually mark an instance healthy
 * POST /admin/strategy/{strategy}     — switch load balancing strategy
 * GET  /admin/simulation              — simulation stats
 * POST /admin/simulation/start        — start load simulation
 * POST /admin/simulation/stop         — stop load simulation
 * POST /admin/simulation/profile/{p}  — change load profile (NORMAL|BURST|SLOW)
 */
@RestController
@RequestMapping("/admin")
public class AdminController {

    private final BackendRegistry registry;
    private final LoadSimulationService simulation;
    private final HealthCheckService healthCheckService;

    public AdminController(BackendRegistry registry,
                           LoadSimulationService simulation,
                           HealthCheckService healthCheckService) {
        this.registry = registry;
        this.simulation = simulation;
        this.healthCheckService = healthCheckService;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        List<BackendInstance> instances = registry.allInstances();
        long healthy = instances.stream().filter(BackendInstance::isHealthy).count();

        Map<String, Object> status = new LinkedHashMap<>();
        status.put("strategy", registry.getStrategy());
        status.put("totalInstances", instances.size());
        status.put("healthyInstances", healthy);
        status.put("unhealthyInstances", instances.size() - healthy);
        status.put("simulationEnabled", simulation.isEnabled());
        status.put("simulationProfile", simulation.getProfile());
        status.put("requestCounts", registry.getRequestCounts());
        return status;
    }

    @GetMapping("/instances")
    public List<Map<String, Object>> instances() {
        return registry.allInstances().stream().map(i -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", i.getId());
            m.put("url", i.getUrl());
            m.put("version", i.getVersion());
            m.put("healthy", i.isHealthy());
            m.put("weight", i.getWeight());
            m.put("responseTimeMs", i.getResponseTimeMs());
            m.put("lastChecked", i.getLastChecked());
            return m;
        }).toList();
    }

    @PostMapping("/instances/{id}/down")
    public ResponseEntity<Map<String, String>> markDown(@PathVariable String id) {
        registry.markUnhealthy(id);
        return ResponseEntity.ok(Map.of("instanceId", id, "status", "marked UNHEALTHY"));
    }

    @PostMapping("/instances/{id}/up")
    public ResponseEntity<Map<String, String>> markUp(@PathVariable String id) {
        registry.markHealthy(id);
        return ResponseEntity.ok(Map.of("instanceId", id, "status", "marked HEALTHY"));
    }

    @PostMapping("/strategy/{strategy}")
    public ResponseEntity<Map<String, String>> setStrategy(@PathVariable String strategy) {
        try {
            registry.setStrategy(BackendRegistry.Strategy.valueOf(strategy.toUpperCase()));
            return ResponseEntity.ok(Map.of("strategy", strategy.toUpperCase(), "status", "applied"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Unknown strategy. Use: ROUND_ROBIN, WEIGHTED, RANDOM"));
        }
    }

    @GetMapping("/simulation")
    public Map<String, Object> simulationStats() {
        return Map.of(
            "enabled", simulation.isEnabled(),
            "profile", simulation.getProfile(),
            "totalRequests", simulation.getTotalRequests(),
            "totalErrors", simulation.getTotalErrors()
        );
    }

    @PostMapping("/simulation/start")
    public Map<String, String> startSimulation() {
        simulation.setEnabled(true);
        return Map.of("simulation", "STARTED", "profile", simulation.getProfile());
    }

    @PostMapping("/simulation/stop")
    public Map<String, String> stopSimulation() {
        simulation.setEnabled(false);
        return Map.of("simulation", "STOPPED");
    }

    @PostMapping("/simulation/profile/{profile}")
    public ResponseEntity<Map<String, String>> setProfile(@PathVariable String profile) {
        String p = profile.toUpperCase();
        if (!List.of("NORMAL", "BURST", "SLOW").contains(p)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Unknown profile. Use: NORMAL, BURST, SLOW"));
        }
        simulation.setProfile(p);
        return ResponseEntity.ok(Map.of("profile", p, "status", "applied"));
    }

    @PostMapping("/health/check")
    public Map<String, String> triggerHealthCheck() {
        healthCheckService.checkAll();
        return Map.of("status", "health check triggered");
    }
}
