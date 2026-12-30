package com.courier.logistics.security;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;

@Component
public class PublicTrackingRateLimiter {

    private static final int PER_IP_LIMIT = 30;

    private static final int GLOBAL_LIMIT = 600;

    private static final long WINDOW_NANOS =
            TimeUnit.MINUTES.toNanos(1);

    private final Map<String, Integer> requestsByAddress =
            new HashMap<>();

    private long windowStartedAt = System.nanoTime();

    private int globalRequests = 0;


    public synchronized boolean allowRequest(
            String remoteAddress) {

        long now = System.nanoTime();

        if (now - windowStartedAt >= WINDOW_NANOS) {

            requestsByAddress.clear();

            globalRequests = 0;

            windowStartedAt = now;
        }

        String address = remoteAddress == null
                ? "unknown"
                : remoteAddress;

        int requests = requestsByAddress
                .getOrDefault(address, 0);

        if (requests >= PER_IP_LIMIT
                || globalRequests >= GLOBAL_LIMIT) {

            return false;
        }

        requestsByAddress.put(address, requests + 1);

        globalRequests++;

        return true;
    }
}