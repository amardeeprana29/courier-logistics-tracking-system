package com.courier.logistics.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.SQLException;
import java.util.concurrent.*;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

import com.courier.logistics.dto.PaymentProcessRequest;
import com.courier.logistics.dto.ShipmentCancellationRequest;
import com.courier.logistics.enums.PaymentMethod;
import com.courier.logistics.exception.*;

class CrossModuleConcurrencyTest extends IntegrationTestSupport {

    private record RaceResult(boolean first, boolean second) {
    }


    // ==================== Concurrency Helpers ====================

    private boolean attempt(
            Runnable operation,
            Class<? extends RuntimeException> expectedException) {

        try {

            operation.run();

            return true;

        } catch (RuntimeException exception) {

            assertInstanceOf(expectedException, exception);

            return false;
        }
    }


    private void awaitLatch(CountDownLatch latch) {

        try {

            assertTrue(
                    latch.await(10, TimeUnit.SECONDS),
                    "Thread synchronization timed out");

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new AssertionError(exception);
        }
    }


    private <T> T awaitFuture(Future<T> future) {

        try {

            return future.get(30, TimeUnit.SECONDS);

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new AssertionError(exception);

        } catch (ExecutionException | TimeoutException exception) {

            throw new AssertionError(exception);
        }
    }


    private RaceResult runRace(
            Callable<Boolean> firstOperation,
            Callable<Boolean> secondOperation) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        try {

            Future<Boolean> first = executor.submit(() -> {

                readyLatch.countDown();

                awaitLatch(startLatch);

                return firstOperation.call();
            });

            Future<Boolean> second = executor.submit(() -> {

                readyLatch.countDown();

                awaitLatch(startLatch);

                return secondOperation.call();
            });

            awaitLatch(readyLatch);

            startLatch.countDown();

            return new RaceResult(
                    awaitFuture(first),
                    awaitFuture(second));

        } finally {

            startLatch.countDown();

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            30, TimeUnit.SECONDS),
                    "Worker threads did not terminate");
        }
    }


    private void assertExactlyOneSuccess(RaceResult result) {

        assertNotEquals(
                result.first(),
                result.second(),
                "Exactly one operation must succeed");
    }


    private void processPayment(Long paymentId) {

        PaymentProcessRequest request =
                new PaymentProcessRequest();

        request.setSuccessful(true);

        var response = paymentService.processPayment(
                paymentId, request);

        assertEquals(200, response.getStatusCode().value());
    }


    private void cancelShipment(Long shipmentId) {

        ShipmentCancellationRequest request =
                new ShipmentCancellationRequest();

        request.setCancellationReason(
                "Concurrent cancellation test");

        request.setLocation("Bengaluru");

        var response = shipmentService.cancelShipment(
                shipmentId, request);

        assertEquals(200, response.getStatusCode().value());
    }


    // ==================== CT-01 ====================
    // Two shipments competing for one delivery agent

    @Test
    void concurrentShipmentCreation_shouldPreventDoubleAssignment()
            throws Exception {

        Long secondCustomerId = createAdditionalCustomer();

        RaceResult result = runRace(

                () -> attempt(
                        () -> createCommittedShipment(
                                customerId,
                                agentId,
                                PaymentMethod.UPI),
                        ShipmentConflictException.class),

                () -> attempt(
                        () -> createCommittedShipment(
                                secondCustomerId,
                                agentId,
                                PaymentMethod.UPI),
                        ShipmentConflictException.class)
        );

        assertExactlyOneSuccess(result);

        assertEquals(1L, count("""
                SELECT COUNT(*)
                FROM shipments
                WHERE delivery_agent_id = ?
                """, agentId));

        Long shipmentId = jdbcTemplate.queryForObject("""
                SELECT id FROM shipments
                WHERE delivery_agent_id = ?
                """, Long.class, agentId);

        assertShipmentStatus(shipmentId, "ORDER_PLACED");
        assertPaymentStatus(shipmentId, "PENDING");

        assertEquals(1L, trackingCount(shipmentId));

        assertEquals(1L, count("""
                SELECT COUNT(*) FROM packages
                WHERE shipment_id = ?
                """, shipmentId));

        assertAgentAvailability(false);

        assertWarehouseInventory(0, "0.00");

        System.out.println("CT-01 PASSED");
    }


    // ==================== CT-02 ====================
    // Concurrent warehouse receipt with limited capacity

    @Test
    void concurrentWarehouseArrival_shouldPreventCapacityOverflow()
            throws Exception {

        Long secondCustomerId = createAdditionalCustomer();
        Long secondAgentId = createAdditionalAgent();

        // Only one shipment can occupy the warehouse

        jdbcTemplate.update("""
                UPDATE warehouses
                SET capacity = 2,
                    capacity_weight = 5.00
                WHERE id = ?
                """, warehouseId);

        Long firstShipmentId = createCommittedShipment(
                customerId, agentId, PaymentMethod.UPI);

        Long secondShipmentId = createCommittedShipment(
                secondCustomerId,
                secondAgentId,
                PaymentMethod.UPI);

        moveToPickedUp(firstShipmentId);
        moveToPickedUp(secondShipmentId);

        long firstHistory = trackingCount(firstShipmentId);
        long secondHistory = trackingCount(secondShipmentId);

        RaceResult result = runRace(

                () -> attempt(
                        () -> updateStatus(
                                firstShipmentId,
                                "IN_WAREHOUSE"),
                        ShipmentConflictException.class),

                () -> attempt(
                        () -> updateStatus(
                                secondShipmentId,
                                "IN_WAREHOUSE"),
                        ShipmentConflictException.class)
        );

        assertExactlyOneSuccess(result);

        Long successfulShipment =
                result.first()
                        ? firstShipmentId
                        : secondShipmentId;

        Long rejectedShipment =
                result.first()
                        ? secondShipmentId
                        : firstShipmentId;

        assertShipmentStatus(
                successfulShipment, "IN_WAREHOUSE");

        assertShipmentStatus(
                rejectedShipment, "PICKED_UP");

        assertWarehouseOccupied(successfulShipment, true);
        assertWarehouseOccupied(rejectedShipment, false);

        assertWarehouseInventory(2, "5.00");

        assertEquals(
                firstHistory + (result.first() ? 1 : 0),
                trackingCount(firstShipmentId));

        assertEquals(
                secondHistory + (result.second() ? 1 : 0),
                trackingCount(secondShipmentId));

        assertAgentAvailability(agentId, false);
        assertAgentAvailability(secondAgentId, false);

        System.out.println("CT-02 PASSED");
    }


    // ==================== CT-03 ====================
    // Prevent duplicate online payment processing

    @Test
    void concurrentPayment_shouldPreventDuplicateProcessing()
            throws Exception {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.UPI);

        Long paymentId = getPaymentId(shipmentId);

        RaceResult result = runRace(

                () -> attempt(
                        () -> processPayment(paymentId),
                        PaymentConflictException.class),

                () -> attempt(
                        () -> processPayment(paymentId),
                        PaymentConflictException.class)
        );

        assertExactlyOneSuccess(result);

        assertPaymentStatus(shipmentId, "SUCCESS");

        assertEquals(1L, count("""
                SELECT COUNT(*)
                FROM payments
                WHERE shipment_id = ?
                  AND transaction_reference IS NOT NULL
                  AND paid_at IS NOT NULL
                """, shipmentId));

        assertEquals(1L, count("""
                SELECT COUNT(*) FROM payments
                WHERE shipment_id = ?
                """, shipmentId));

        assertShipmentStatus(shipmentId, "ORDER_PLACED");

        assertAgentAvailability(false);

        System.out.println("CT-03 PASSED");
    }


    // ==================== CT-04 ====================
    // Concurrent payment processing versus cancellation

    @Test
    void concurrentPaymentAndCancellation_shouldRemainConsistent()
            throws Exception {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.UPI);

        Long paymentId = getPaymentId(shipmentId);

        long originalHistory = trackingCount(shipmentId);

        RaceResult result = runRace(

                () -> attempt(
                        () -> processPayment(paymentId),
                        PaymentConflictException.class),

                () -> {

                    cancelShipment(shipmentId);

                    return true;
                }
        );

        // Cancellation must succeed in either execution order

        assertTrue(result.second());

        assertShipmentStatus(shipmentId, "CANCELLED");

        if (result.first()) {

            // Payment completed first, then refunded

            assertPaymentStatus(shipmentId, "REFUNDED");

            assertEquals(1L, count("""
                    SELECT COUNT(*) FROM payments
                    WHERE shipment_id = ?
                      AND transaction_reference IS NOT NULL
                      AND paid_at IS NOT NULL
                    """, shipmentId));

        } else {

            // Cancellation completed first, payment rejected

            assertPaymentStatus(shipmentId, "CANCELLED");

            assertNoPaymentTransactionDetails(shipmentId);
        }

        assertAgentAvailability(true);

        assertWarehouseOccupied(shipmentId, false);

        assertWarehouseInventory(0, "0.00");

        assertEquals(
                originalHistory + 1,
                trackingCount(shipmentId));

        System.out.println("CT-04 PASSED");
    }


    // ==================== CT-05 ====================
    // Reject duplicate simultaneous status transitions

    @Test
    void concurrentStatusUpdates_shouldPreventDuplicateTransition()
            throws Exception {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.UPI);

        long originalHistory = trackingCount(shipmentId);

        RaceResult result = runRace(

                () -> attempt(
                        () -> updateStatus(
                                shipmentId,
                                "PICKUP_SCHEDULED"),
                        InvalidShipmentStatusTransitionException.class),

                () -> attempt(
                        () -> updateStatus(
                                shipmentId,
                                "PICKUP_SCHEDULED"),
                        InvalidShipmentStatusTransitionException.class)
        );

        assertExactlyOneSuccess(result);

        assertShipmentStatus(
                shipmentId, "PICKUP_SCHEDULED");

        assertEquals(
                originalHistory + 1,
                trackingCount(shipmentId));

        assertEquals(1L, count("""
                SELECT COUNT(*)
                FROM tracking_history
                WHERE shipment_id = ?
                  AND previous_status = 'ORDER_PLACED'
                  AND status = 'PICKUP_SCHEDULED'
                """, shipmentId));

        assertAgentAvailability(false);

        System.out.println("CT-05 PASSED");
    }


    // ==================== CT-06 ====================
    // Verify actual MySQL pessimistic row lock

    @Test
    void pessimisticWriteLock_shouldBlockConcurrentTransaction()
            throws Exception {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.UPI);

        ExecutorService executor =
                Executors.newSingleThreadExecutor();

        try {

            Future<Long> waitingTransaction =
                    transactionTemplate.execute(status -> {

                        // Transaction A acquires the row lock

                        shipmentRepository
                                .findByIdForUpdate(shipmentId)
                                .orElseThrow();

                        // Transaction B attempts immediate acquisition

                        Future<Integer> lockProbe =
                                executor.submit(() -> {

                                    DataAccessException exception =
                                            assertThrows(
                                                    DataAccessException.class,
                                                    () -> transactionTemplate
                                                            .executeWithoutResult(
                                                                    tx -> {

                                                                        jdbcTemplate
                                                                                .queryForObject("""
                                                                                        SELECT id
                                                                                        FROM shipments
                                                                                        WHERE id = ?
                                                                                        FOR UPDATE NOWAIT
                                                                                        """,
                                                                                        Long.class,
                                                                                        shipmentId);
                                                                    }));

                                    Throwable cause = exception;

                                    while (cause != null) {

                                        if (cause instanceof SQLException sql) {

                                            return sql.getErrorCode();
                                        }

                                        cause = cause.getCause();
                                    }

                                    throw new AssertionError(
                                            "SQL exception was not found",
                                            exception);
                                });

                        // MySQL NOWAIT lock acquisition failure

                        assertEquals(
                                3572,
                                awaitFuture(lockProbe));

                        CountDownLatch lockAttempt =
                                new CountDownLatch(1);

                        // Transaction C waits for the existing lock

                        Future<Long> waiting =
                                executor.submit(() ->
                                        transactionTemplate.execute(tx -> {

                                            lockAttempt.countDown();

                                            return shipmentRepository
                                                    .findByIdForUpdate(
                                                            shipmentId)
                                                    .orElseThrow()
                                                    .getId();
                                        }));

                        awaitLatch(lockAttempt);

                        // Transaction A still owns the lock

                        assertThrows(
                                TimeoutException.class,
                                () -> waiting.get(
                                        500,
                                        TimeUnit.MILLISECONDS));

                        // Returning releases Transaction A's lock

                        return waiting;
                    });

            assertNotNull(waitingTransaction);

            assertEquals(
                    shipmentId,
                    awaitFuture(waitingTransaction));

            assertShipmentStatus(shipmentId, "ORDER_PLACED");

            System.out.println("CT-06 PASSED");

        } finally {

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            30, TimeUnit.SECONDS));
        }
    }
}