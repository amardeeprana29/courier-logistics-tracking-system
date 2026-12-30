package com.courier.logistics.ai;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.courier.logistics.exception.AiRateLimitException;
import com.courier.logistics.exception.AiServiceUnavailableException;

@Component
@ConditionalOnProperty(
        name = "courier.ai.enabled",
        havingValue = "true"
)
public class AiRequestGuard {

    private final int maxRequests;

    private final long windowNanos =
            Duration.ofMinutes(1).toNanos();

    private final Map<String, ArrayDeque<Long>> requests =
            new HashMap<>();

    private final Semaphore inferenceSlots;

    public AiRequestGuard(
            @Value("${courier.ai.rate-limit:5}")
            int maxRequests,

            @Value("${courier.ai.max-concurrent-requests:1}")
            int maxConcurrentRequests) {

        if (maxRequests < 1 || maxConcurrentRequests < 1) {
            throw new IllegalArgumentException(
                    "AI resource limits must be positive");
        }

        this.maxRequests = maxRequests;

        this.inferenceSlots =
                new Semaphore(maxConcurrentRequests);
    }

    // 1. Per-account rate limiting

    public synchronized void checkRateLimit(String accountKey) {

        long now = System.nanoTime();

        requests.entrySet().removeIf(entry -> {

            ArrayDeque<Long> timestamps = entry.getValue();

            while (!timestamps.isEmpty()
                    && now - timestamps.peekFirst() >= windowNanos) {

                timestamps.removeFirst();
            }

            return timestamps.isEmpty();
        });

        ArrayDeque<Long> timestamps =
                requests.computeIfAbsent(
                        accountKey,
                        key -> new ArrayDeque<>());

        if (timestamps.size() >= maxRequests) {

            throw new AiRateLimitException(
                    "AI request limit exceeded. Please try again later.");
        }

        timestamps.addLast(now);
    }

    // 2. Acquire inference slot

    public void acquire() {

        if (!inferenceSlots.tryAcquire()) {

            throw new AiServiceUnavailableException(
                    "AI assistant is busy. Please try again later.");
        }
    }

    // 3. Release inference slot

    public void release() {

        inferenceSlots.release();
    }
}