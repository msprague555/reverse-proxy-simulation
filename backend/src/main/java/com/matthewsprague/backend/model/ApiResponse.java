package com.matthewsprague.backend.model;

import java.time.Instant;

public class ApiResponse {

    private String instanceId;
    private String version;
    private String message;
    private long processingTimeMs;
    private Instant timestamp;

    public ApiResponse() {}

    public ApiResponse(String instanceId, String version, String message, long processingTimeMs) {
        this.instanceId = instanceId;
        this.version = version;
        this.message = message;
        this.processingTimeMs = processingTimeMs;
        this.timestamp = Instant.now();
    }

    public String getInstanceId() { return instanceId; }
    public void setInstanceId(String instanceId) { this.instanceId = instanceId; }

    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public long getProcessingTimeMs() { return processingTimeMs; }
    public void setProcessingTimeMs(long processingTimeMs) { this.processingTimeMs = processingTimeMs; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
