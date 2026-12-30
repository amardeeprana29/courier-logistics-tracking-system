package com.courier.logistics.integration;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.courier.logistics.dto.PaymentProcessRequest;
import com.courier.logistics.dto.ShipmentCancellationRequest;
import com.courier.logistics.enums.PaymentMethod;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/courier_logistics_test_db",
        "spring.datasource.username=courier_test",
        "spring.datasource.password=${COURIER_TEST_DB_PASSWORD}"
})
@ActiveProfiles("test")
class TransactionRollbackTest extends IntegrationTestSupport {

    // ==================================================
    // RB-01 - Shipment Creation Rollback
    // ==================================================

    @Test
    void shipmentCreation_shouldRollbackEntireAggregate() {

        assertEquals(0L, shipmentCount());

        assertAgentAvailability(true);

        final Long[] generatedId = new Long[1];

        executeAndRollback(() -> {

            var response = shipmentService.createShipment(
                    createShipmentRequest(PaymentMethod.UPI));

            assertEquals(201, response.getStatusCode().value());

            generatedId[0] =
                    response.getBody().getData().getId();

            entityManager.flush();

            assertEquals(1L, shipmentCount());

            assertEquals(1L, count("""
                    SELECT COUNT(*) FROM payments
                    WHERE shipment_id = ?
                    """, generatedId[0]));

            assertEquals(1L, count("""
                    SELECT COUNT(*) FROM packages
                    WHERE shipment_id = ?
                    """, generatedId[0]));

            assertEquals(1L, trackingCount(generatedId[0]));

            assertAgentAvailability(false);
        });

        assertNotNull(generatedId[0]);

        assertEquals(0L, shipmentCount());

        assertEquals(0L, count("""
                SELECT COUNT(*) FROM payments
                WHERE shipment_id = ?
                """, generatedId[0]));

        assertEquals(0L, count("""
                SELECT COUNT(*) FROM packages
                WHERE shipment_id = ?
                """, generatedId[0]));

        assertEquals(0L, trackingCount(generatedId[0]));

        assertAgentAvailability(true);

        assertWarehouseInventory(0, "0.00");

        System.out.println("RB-01 PASSED");
    }


    // ==================================================
    // RB-02 - Warehouse Arrival Rollback
    // ==================================================

    @Test
    void warehouseArrival_shouldRollbackInventoryIncrease() {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.UPI);

        moveToPickedUp(shipmentId);

        long originalTrackingCount = trackingCount(shipmentId);

        assertWarehouseInventory(0, "0.00");

        executeAndRollback(() -> {

            updateStatus(shipmentId, "IN_WAREHOUSE");

            entityManager.flush();

            assertShipmentStatus(shipmentId, "IN_WAREHOUSE");

            assertWarehouseInventory(2, "5.00");

            assertWarehouseOccupied(shipmentId, true);

            assertEquals(
                    originalTrackingCount + 1,
                    trackingCount(shipmentId));
        });

        assertShipmentStatus(shipmentId, "PICKED_UP");

        assertWarehouseInventory(0, "0.00");

        assertWarehouseOccupied(shipmentId, false);

        assertEquals(
                originalTrackingCount,
                trackingCount(shipmentId));

        assertAgentAvailability(false);

        System.out.println("RB-02 PASSED");
    }


    // ==================================================
    // RB-03 - Warehouse Dispatch Rollback
    // ==================================================

    @Test
    void warehouseDispatch_shouldRollbackInventoryRelease() {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.UPI);

        moveToWarehouse(shipmentId);

        long originalTrackingCount = trackingCount(shipmentId);

        assertWarehouseInventory(2, "5.00");

        executeAndRollback(() -> {

            updateStatus(shipmentId, "IN_TRANSIT");

            entityManager.flush();

            assertShipmentStatus(shipmentId, "IN_TRANSIT");

            assertWarehouseInventory(0, "0.00");

            assertWarehouseOccupied(shipmentId, false);

            assertEquals(
                    originalTrackingCount + 1,
                    trackingCount(shipmentId));
        });

        assertShipmentStatus(shipmentId, "IN_WAREHOUSE");

        assertWarehouseInventory(2, "5.00");

        assertWarehouseOccupied(shipmentId, true);

        assertEquals(
                originalTrackingCount,
                trackingCount(shipmentId));

        assertAgentAvailability(false);

        System.out.println("RB-03 PASSED");
    }


    // ==================================================
    // RB-04 - Online Payment Processing Rollback
    // ==================================================

    @Test
    void onlinePayment_shouldRollbackSuccessfulPayment() {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.UPI);

        Long paymentId = getPaymentId(shipmentId);

        long originalTrackingCount = trackingCount(shipmentId);

        assertPaymentStatus(shipmentId, "PENDING");

        PaymentProcessRequest request =
                new PaymentProcessRequest();

        request.setSuccessful(true);

        executeAndRollback(() -> {

            var response = paymentService.processPayment(
                    paymentId, request);

            assertEquals(200, response.getStatusCode().value());

            entityManager.flush();

            assertPaymentStatus(shipmentId, "SUCCESS");

            assertEquals(1L, count("""
                    SELECT COUNT(*)
                    FROM payments
                    WHERE id = ?
                      AND transaction_reference IS NOT NULL
                      AND paid_at IS NOT NULL
                    """, paymentId));
        });

        assertPaymentStatus(shipmentId, "PENDING");

        assertNoPaymentTransactionDetails(shipmentId);

        assertShipmentStatus(shipmentId, "ORDER_PLACED");

        assertEquals(
                originalTrackingCount,
                trackingCount(shipmentId));

        assertAgentAvailability(false);

        System.out.println("RB-04 PASSED");
    }


    // ==================================================
    // RB-05 - COD Delivery Rollback
    // ==================================================

    @Test
    void cashDelivery_shouldRollbackPaymentAndAgentRelease() {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.CASH);

        moveToOutForDelivery(shipmentId);

        long originalTrackingCount = trackingCount(shipmentId);

        assertPaymentStatus(shipmentId, "PENDING");

        assertAgentAvailability(false);

        executeAndRollback(() -> {

            updateStatus(shipmentId, "DELIVERED");

            entityManager.flush();

            assertShipmentStatus(shipmentId, "DELIVERED");

            assertPaymentStatus(shipmentId, "SUCCESS");

            assertAgentAvailability(true);

            assertEquals(1L, count("""
                    SELECT COUNT(*)
                    FROM shipments
                    WHERE id = ?
                      AND delivered_at IS NOT NULL
                    """, shipmentId));

            assertEquals(1L, count("""
                    SELECT COUNT(*)
                    FROM payments
                    WHERE shipment_id = ?
                      AND paid_at IS NOT NULL
                    """, shipmentId));

            assertEquals(
                    originalTrackingCount + 1,
                    trackingCount(shipmentId));
        });

        assertShipmentStatus(shipmentId, "OUT_FOR_DELIVERY");

        assertPaymentStatus(shipmentId, "PENDING");

        assertAgentAvailability(false);

        assertNoPaymentTransactionDetails(shipmentId);

        assertEquals(1L, count("""
                SELECT COUNT(*)
                FROM shipments
                WHERE id = ?
                  AND delivered_at IS NULL
                """, shipmentId));

        assertEquals(
                originalTrackingCount,
                trackingCount(shipmentId));

        assertWarehouseInventory(0, "0.00");

        System.out.println("RB-05 PASSED");
    }


    // ==================================================
    // RB-06 - Shipment Cancellation and Refund Rollback
    // ==================================================

    @Test
    void shipmentCancellation_shouldRollbackPaymentRefund() {

        Long shipmentId = createCommittedShipment(
                PaymentMethod.UPI);

        Long paymentId = getPaymentId(shipmentId);

        PaymentProcessRequest paymentRequest =
                new PaymentProcessRequest();

        paymentRequest.setSuccessful(true);

        paymentService.processPayment(
                paymentId, paymentRequest);

        assertPaymentStatus(shipmentId, "SUCCESS");

        String originalReference =
                jdbcTemplate.queryForObject("""
                        SELECT transaction_reference
                        FROM payments
                        WHERE id = ?
                        """, String.class, paymentId);

        var originalPaidAt =
                jdbcTemplate.queryForObject("""
                        SELECT paid_at
                        FROM payments
                        WHERE id = ?
                        """, java.sql.Timestamp.class, paymentId);

        long originalTrackingCount = trackingCount(shipmentId);

        ShipmentCancellationRequest cancellationRequest =
                new ShipmentCancellationRequest();

        cancellationRequest.setCancellationReason(
                "Rollback test cancellation");

        cancellationRequest.setLocation("Bengaluru");

        executeAndRollback(() -> {

            var response = shipmentService.cancelShipment(
                    shipmentId, cancellationRequest);

            assertEquals(200, response.getStatusCode().value());

            entityManager.flush();

            assertShipmentStatus(shipmentId, "CANCELLED");

            assertPaymentStatus(shipmentId, "REFUNDED");

            assertAgentAvailability(true);

            assertEquals(1L, count("""
                    SELECT COUNT(*)
                    FROM shipments
                    WHERE id = ?
                      AND cancelled_at IS NOT NULL
                      AND cancellation_reason IS NOT NULL
                    """, shipmentId));

            assertEquals(
                    originalTrackingCount + 1,
                    trackingCount(shipmentId));
        });

        assertShipmentStatus(shipmentId, "ORDER_PLACED");

        assertPaymentStatus(shipmentId, "SUCCESS");

        assertAgentAvailability(false);

        assertEquals(originalReference,
                jdbcTemplate.queryForObject("""
                        SELECT transaction_reference
                        FROM payments
                        WHERE id = ?
                        """, String.class, paymentId));

        assertEquals(originalPaidAt,
                jdbcTemplate.queryForObject("""
                        SELECT paid_at
                        FROM payments
                        WHERE id = ?
                        """, java.sql.Timestamp.class, paymentId));

        assertEquals(1L, count("""
                SELECT COUNT(*)
                FROM shipments
                WHERE id = ?
                  AND cancelled_at IS NULL
                  AND cancellation_reason IS NULL
                """, shipmentId));

        assertEquals(
                originalTrackingCount,
                trackingCount(shipmentId));

        System.out.println("RB-06 PASSED");
    }
}