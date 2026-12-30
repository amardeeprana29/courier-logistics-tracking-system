package com.courier.logistics.security;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LoginRateLimiter {

    private static final long WINDOW_NANOS =
            TimeUnit.MINUTES.toNanos(1);

    private final int perIpLimit;
    private final int globalLimit;

    private final Map<String, Integer> requestsByAddress =
            new HashMap<>();

    private long windowStartedAt = System.nanoTime();
    private int globalRequests = 0;

    public LoginRateLimiter(
            @Value("${courier.security.login.rate-limit.per-ip:10}")
            int perIpLimit,

            @Value("${courier.security.login.rate-limit.global:300}")
            int globalLimit) {

        if (perIpLimit < 1 || globalLimit < perIpLimit) {
            throw new IllegalArgumentException(
                    "Invalid login rate limit configuration");
        }

        this.perIpLimit = perIpLimit;
        this.globalLimit = globalLimit;
    }

    // Count login requests before expensive authentication work.
    // The global limit also bounds the size of the per-address map.

    public synchronized boolean allowRequest(String remoteAddress) {

        long now = System.nanoTime();

        if (now - windowStartedAt >= WINDOW_NANOS) {
            requestsByAddress.clear();
            globalRequests = 0;
            windowStartedAt = now;
        }

        String address =
                remoteAddress == null || remoteAddress.isBlank()
                        ? "unknown"
                        : remoteAddress;

        int requests = requestsByAddress.getOrDefault(address, 0);

        if (requests >= perIpLimit || globalRequests >= globalLimit) {
            return false;
        }

        requestsByAddress.put(address, requests + 1);
        globalRequests++;

        return true;
    }
}
