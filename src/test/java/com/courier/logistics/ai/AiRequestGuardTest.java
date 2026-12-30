package com.courier.logistics.ai;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.courier.logistics.exception.AiRateLimitException;
import com.courier.logistics.exception.AiServiceUnavailableException;

class AiRequestGuardTest {

    private AiRequestGuard guard;

    @BeforeEach
    void setUp() {
        guard = new AiRequestGuard(5, 1);
    }

    // 1. Allow requests within rate limit

    @Test
    void shouldAllowFiveRequests() {

        assertDoesNotThrow(() -> {

            for (int i = 0; i < 5; i++) {
                guard.checkRateLimit("customer1");
            }
        });
    }

    // 2. Reject sixth request

    @Test
    void shouldRejectSixthRequest() {

        for (int i = 0; i < 5; i++) {
            guard.checkRateLimit("customer1");
        }

        assertThrows(
                AiRateLimitException.class,
                () -> guard.checkRateLimit("customer1"));
    }

    // 3. Maintain separate account limits

    @Test
    void shouldMaintainIndependentAccountLimits() {

        for (int i = 0; i < 5; i++) {
            guard.checkRateLimit("customer1");
        }

        assertThrows(
                AiRateLimitException.class,
                () -> guard.checkRateLimit("customer1"));

        assertDoesNotThrow(
                () -> guard.checkRateLimit("customer2"));
    }

    // 4. Allow first inference request

    @Test
    void shouldAcquireAvailableSlot() {

        assertDoesNotThrow(guard::acquire);

        guard.release();
    }

    // 5. Reject simultaneous inference request

    @Test
    void shouldRejectWhenAssistantIsBusy() {

        guard.acquire();

        try {

            assertThrows(
                    AiServiceUnavailableException.class,
                    guard::acquire);

        } finally {
            guard.release();
        }
    }

    // 6. Allow requests after slot release

    @Test
    void shouldAllowRequestAfterRelease() {

        guard.acquire();
        guard.release();

        assertDoesNotThrow(guard::acquire);

        guard.release();
    }

    // 7. Reject invalid rate limit

    @Test
    void shouldRejectInvalidRateLimit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AiRequestGuard(0, 1));
    }

    // 8. Reject invalid concurrency limit

    @Test
    void shouldRejectInvalidConcurrencyLimit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AiRequestGuard(5, 0));
    }
}