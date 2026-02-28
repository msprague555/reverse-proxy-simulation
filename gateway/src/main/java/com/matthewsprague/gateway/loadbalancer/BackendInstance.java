package com.matthewsprague.gateway.loadbalancer;

public class BackendInstance {

    private final String id;
    private final String url;
    private final int weight;
    private volatile boolean healthy = true;
    private volatile long lastChecked;
    private volatile long responseTimeMs = 0;

    public BackendInstance(String id, String url, int weight) {
        this.id = id;
        this.url = url;
        this.weight = weight;
        this.lastChecked = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public String getUrl() { return url; }
    public int getWeight() { return weight; }
    public boolean isHealthy() { return healthy; }
    public void setHealthy(boolean healthy) { this.healthy = healthy; }
    public long getLastChecked() { return lastChecked; }
    public void setLastChecked(long lastChecked) { this.lastChecked = lastChecked; }
    public long getResponseTimeMs() { return responseTimeMs; }
    public void setResponseTimeMs(long responseTimeMs) { this.responseTimeMs = responseTimeMs; }

    public String getVersion() {
        return id.startsWith("v1") ? "v1" : "v2";
    }

    @Override
    public String toString() {
        return id + " [" + url + "] healthy=" + healthy + " weight=" + weight;
    }
}
