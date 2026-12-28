package com.example.gateway.entity;
import java.time.Instant;
public record ApiLog(String id, String clientId, String path, String method, int status, long durationMs, Instant timestamp) {}
