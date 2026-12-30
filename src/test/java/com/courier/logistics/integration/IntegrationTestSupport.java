package com.courier.logistics.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import javax.sql.DataSource;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.courier.logistics.dto.*;
import com.courier.logistics.entity.*;
import com.courier.logistics.enums.*;
import com.courier.logistics.repository.*;
import com.courier.logistics.service.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/courier_logistics_test_db",
        "spring.datasource.username=courier_test",
        "spring.datasource.password=${COURIER_TEST_DB_PASSWORD}"
})
@ActiveProfiles("test")
abstract class IntegrationTestSupport {

    @Autowired
    protected ShipmentService shipmentService;

    @Autowired
    protected PaymentService paymentService;

    @Autowired
    protected CustomerRepository customerRepository;

    @Autowired
    protected DeliveryAgentRepository deliveryAgentRepository;

    @Autowired
    protected WarehouseRepository warehouseRepository;

    @Autowired
    protected ShipmentRepository shipmentRepository;

    @Autowired
    protected PlatformTransactionManager transactionManager;

    @Autowired
    protected EntityManager entityManager;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected DataSource dataSource;

    protected TransactionTemplate transactionTemplate;

    protected Long customerId;
    protected Long agentId;
    protected Long warehouseId;

    private boolean databaseVerified;

    private final List<Long> customerIds = new ArrayList<>();
    private final List<Long> agentIds = new ArrayList<>();


    protected static class ForcedRollbackException
            extends RuntimeException {

        private static final long serialVersionUID = 1L;

        ForcedRollbackException() {
            super("Intentional failure after database flush");
        }
    }


    // ==================== Fixture Setup ====================

    @BeforeEach
    void setUp() throws Exception {

        try (var connection = dataSource.getConnection()) {

            assertEquals(
                    "courier_logistics_test_db",
                    connection.getCatalog());

            databaseVerified = true;
        }

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        customerId = createAdditionalCustomer();
        agentId = createAdditionalAgent();

        warehouseId = createWarehouse();
    }


    private String token() {
        return UUID.randomUUID().toString().replace("-", "");
    }


    private String contact() {
        return Long.toString(
                ThreadLocalRandom.current().nextLong(
                        7000000000L, 10000000000L));
    }


    protected Long createAdditionalCustomer() {

        Customer customer = new Customer();

        customer.setName("Integration Test Customer");
        customer.setEmail("customer-" + token() + "@example.com");
        customer.setContact(contact());
        customer.setAddress("Bengaluru Test Address");
        customer.setActive(true);

        Long id = customerRepository
                .saveAndFlush(customer).getId();

        customerIds.add(id);

        return id;
    }


    protected Long createAdditionalAgent() {

        DeliveryAgent agent = new DeliveryAgent();

        agent.setName("Integration Test Agent");
        agent.setEmail("agent-" + token() + "@example.com");
        agent.setContact(contact());

        agent.setVehicleNumber(
                "TEST-" + token().substring(0, 12));

        agent.setLicenseNumber(
                "LIC-" + token().substring(0, 12));

        agent.setVehicleType(VehicleType.values()[0]);
        agent.setAvailabilityStatus(true);
        agent.setRating(0.0);
        agent.setActive(true);

        Long id = deliveryAgentRepository
                .saveAndFlush(agent).getId();

        agentIds.add(id);

        return id;
    }


    private Long createWarehouse() {

        Warehouse warehouse = new Warehouse();

        warehouse.setWarehouseName("Integration Test Warehouse");
        warehouse.setWarehouseCode("IT-" + token().substring(0, 12));
        warehouse.setEmail("warehouse-" + token() + "@example.com");
        warehouse.setContact(contact());
        warehouse.setAddress("Test Warehouse Address");
        warehouse.setCity("Bengaluru");
        warehouse.setState("Karnataka");
        warehouse.setPincode("560001");

        warehouse.setCapacity(100);
        warehouse.setCapacityWeight(new BigDecimal("1000.00"));

        warehouse.setCurrentOccupancy(0);
        warehouse.setCurrentWeight(new BigDecimal("0.00"));

        warehouse.setOperationalStatus(WarehouseStatus.OPEN);
        warehouse.setActive(true);

        return warehouseRepository.saveAndFlush(warehouse).getId();
    }

 // ==================== Fixture Cleanup ====================

    @AfterEach
    void cleanUp() {

        if (!databaseVerified || transactionTemplate == null) {

            return;
        }

        transactionTemplate.executeWithoutResult(status -> {

            for (Long id : customerIds) {

                jdbcTemplate.update(
                        "DELETE FROM user_accounts WHERE customer_id = ?",
                        id);

                jdbcTemplate.update("""
                        DELETE FROM tracking_history
                        WHERE shipment_id IN (
                            SELECT id FROM shipments
                            WHERE customer_id = ?
                        )
                        """, id);

                jdbcTemplate.update("""
                        DELETE FROM payments
                        WHERE shipment_id IN (
                            SELECT id FROM shipments
                            WHERE customer_id = ?
                        )
                        """, id);

                jdbcTemplate.update("""
                        DELETE FROM packages
                        WHERE shipment_id IN (
                            SELECT id FROM shipments
                            WHERE customer_id = ?
                        )
                        """, id);

                jdbcTemplate.update(
                        "DELETE FROM shipments WHERE customer_id = ?",
                        id);

                jdbcTemplate.update(
                        "DELETE FROM customers WHERE id = ?",
                        id);
            }

            for (Long id : agentIds) {

                jdbcTemplate.update(
                        "DELETE FROM user_accounts WHERE delivery_agent_id = ?",
                        id);

                jdbcTemplate.update(
                        "DELETE FROM delivery_agents WHERE id = ?",
                        id);
            }

            if (warehouseId != null) {

                jdbcTemplate.update(
                        "DELETE FROM warehouses WHERE id = ?",
                        warehouseId);
            }

        });
    }
    
    // ==================== Shipment Fixtures ====================

    protected ShipmentRequest createShipmentRequest(
            PaymentMethod paymentMethod) {

        return createShipmentRequest(
                customerId, agentId, paymentMethod);
    }


    protected ShipmentRequest createShipmentRequest(
            Long selectedCustomerId,
            Long selectedAgentId,
            PaymentMethod paymentMethod) {

        ShipmentRequest request = new ShipmentRequest();

        request.setCustomerId(selectedCustomerId);
        request.setDeliveryAgentId(selectedAgentId);
        request.setWarehouseId(warehouseId);

        request.setSource("Bengaluru");
        request.setDestination("Hyderabad");
        request.setWeight(new BigDecimal("5.00"));

        request.setSenderName("Test Sender");
        request.setSenderContact("9876543210");
        request.setPickupAddress("Test Pickup Address");
        request.setPickupPincode("560001");

        request.setReceiverName("Test Receiver");
        request.setReceiverContact("9876543211");
        request.setDeliveryAddress("Test Delivery Address");
        request.setDeliveryPincode("500001");

        request.setDeliveryDate(LocalDate.now().plusDays(5));
        request.setPaymentMethod(paymentMethod);

        PackageRequest packageRequest = new PackageRequest();

        packageRequest.setPackageType(PackageType.values()[0]);
        packageRequest.setPackageCount(2);
        packageRequest.setFragile(false);
        packageRequest.setLength(new BigDecimal("20.00"));
        packageRequest.setWidth(new BigDecimal("15.00"));
        packageRequest.setHeight(new BigDecimal("10.00"));
        packageRequest.setDescription("Integration Test Package");

        request.setPackageEntity(packageRequest);

        return request;
    }


    protected Long createCommittedShipment(
            PaymentMethod paymentMethod) {

        return createCommittedShipment(
                customerId, agentId, paymentMethod);
    }


    protected Long createCommittedShipment(
            Long selectedCustomerId,
            Long selectedAgentId,
            PaymentMethod paymentMethod) {

        var response = shipmentService.createShipment(
                createShipmentRequest(
                        selectedCustomerId,
                        selectedAgentId,
                        paymentMethod));

        assertEquals(201, response.getStatusCode().value());
        assertNotNull(response.getBody());

        return response.getBody().getData().getId();
    }


    // ==================== Lifecycle Helpers ====================

    protected void updateStatus(Long shipmentId, String status) {

        ShipmentStatusUpdateRequest request =
                new ShipmentStatusUpdateRequest();

        request.setStatus(status);
        request.setLocation("Bengaluru");
        request.setRemarks("Integration test");

        var response = shipmentService.updateShipmentStatus(
                shipmentId, request);

        assertEquals(200, response.getStatusCode().value());
    }


    protected void moveToPickedUp(Long shipmentId) {

        updateStatus(shipmentId, "PICKUP_SCHEDULED");
        updateStatus(shipmentId, "PICKED_UP");
    }


    protected void moveToWarehouse(Long shipmentId) {

        moveToPickedUp(shipmentId);
        updateStatus(shipmentId, "IN_WAREHOUSE");
    }


    protected void moveToOutForDelivery(Long shipmentId) {

        moveToWarehouse(shipmentId);
        updateStatus(shipmentId, "IN_TRANSIT");
        updateStatus(shipmentId, "OUT_FOR_DELIVERY");
    }


    // ==================== Rollback Helper ====================

    protected void executeAndRollback(Runnable operation) {

        assertThrows(
                ForcedRollbackException.class,
                () -> transactionTemplate.executeWithoutResult(
                        status -> {

                            operation.run();

                            entityManager.flush();

                            throw new ForcedRollbackException();
                        }));
    }


    // ==================== Database Verification ====================

    protected long count(String sql, Object... args) {

        Long result = jdbcTemplate.queryForObject(
                sql, Long.class, args);

        assertNotNull(result);

        return result;
    }


    protected long shipmentCount() {

        return count("""
                SELECT COUNT(*) FROM shipments
                WHERE customer_id = ?
                """, customerId);
    }


    protected long trackingCount(Long shipmentId) {

        return count("""
                SELECT COUNT(*) FROM tracking_history
                WHERE shipment_id = ?
                """, shipmentId);
    }


    protected Long getPaymentId(Long shipmentId) {

        return jdbcTemplate.queryForObject("""
                SELECT id FROM payments
                WHERE shipment_id = ?
                """, Long.class, shipmentId);
    }


    protected String getShipmentStatus(Long shipmentId) {

        return jdbcTemplate.queryForObject("""
                SELECT status FROM shipments
                WHERE id = ?
                """, String.class, shipmentId);
    }


    protected void assertShipmentStatus(
            Long shipmentId, String expectedStatus) {

        assertEquals(
                expectedStatus,
                getShipmentStatus(shipmentId));
    }


    protected void assertPaymentStatus(
            Long shipmentId, String expectedStatus) {

        String actualStatus = jdbcTemplate.queryForObject("""
                SELECT payment_status FROM payments
                WHERE shipment_id = ?
                """, String.class, shipmentId);

        assertEquals(expectedStatus, actualStatus);
    }


    protected void assertAgentAvailability(boolean expected) {

        assertAgentAvailability(agentId, expected);
    }


    protected void assertAgentAvailability(
            Long selectedAgentId, boolean expected) {

        Boolean available = jdbcTemplate.queryForObject("""
                SELECT availability_status
                FROM delivery_agents
                WHERE id = ?
                """, Boolean.class, selectedAgentId);

        assertEquals(expected, available);
    }


    protected void assertWarehouseInventory(
            int expectedCount, String expectedWeight) {

        Integer occupancy = jdbcTemplate.queryForObject("""
                SELECT current_occupancy FROM warehouses
                WHERE id = ?
                """, Integer.class, warehouseId);

        BigDecimal weight = jdbcTemplate.queryForObject("""
                SELECT current_weight FROM warehouses
                WHERE id = ?
                """, BigDecimal.class, warehouseId);

        assertEquals(expectedCount, occupancy);

        assertNotNull(weight);

        assertEquals(
                0,
                new BigDecimal(expectedWeight).compareTo(weight));
    }


    protected void assertWarehouseOccupied(
            Long shipmentId, boolean expected) {

        Boolean occupied = jdbcTemplate.queryForObject("""
                SELECT warehouse_occupied FROM shipments
                WHERE id = ?
                """, Boolean.class, shipmentId);

        assertEquals(expected, occupied);
    }


    protected void assertNoPaymentTransactionDetails(
            Long shipmentId) {

        assertEquals(1L, count("""
                SELECT COUNT(*) FROM payments
                WHERE shipment_id = ?
                  AND transaction_reference IS NULL
                  AND paid_at IS NULL
                """, shipmentId));
    }
}