package com.courier.logistics.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.courier.logistics.dto.ShipmentRequest;
import com.courier.logistics.dto.PackageRequest;
import com.courier.logistics.dto.ShipmentStatusUpdateRequest;

import com.courier.logistics.entity.Customer;
import com.courier.logistics.entity.DeliveryAgent;
import com.courier.logistics.entity.Shipment;
import com.courier.logistics.entity.Warehouse;
import com.courier.logistics.entity.Payment;

import java.time.LocalDateTime;
import java.util.Set;

import org.mockito.InOrder;

import com.courier.logistics.dto.ShipmentCancellationRequest;
import com.courier.logistics.dto.ShipmentAgentUpdateRequest;

import com.courier.logistics.entity.PackageEntity;
import com.courier.logistics.entity.TrackingHistory;

import com.courier.logistics.enums.PackageType;
import com.courier.logistics.enums.ShipmentStatus;
import com.courier.logistics.enums.WarehouseStatus;
import com.courier.logistics.enums.PaymentMethod;
import com.courier.logistics.enums.PaymentStatus;

import com.courier.logistics.exception.*;

import com.courier.logistics.repository.CustomerRepository;
import com.courier.logistics.repository.DeliveryAgentRepository;
import com.courier.logistics.repository.ShipmentRepository;
import com.courier.logistics.repository.WarehouseRepository;

@ExtendWith(MockitoExtension.class)
class ShipmentServiceTest {

    @Mock
    private ShipmentRepository shipmentRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private DeliveryAgentRepository deliveryAgentRepository;

    @Mock
    private WarehouseRepository warehouseRepository;

    @InjectMocks
    private ShipmentService shipmentService;


    // ==================== Helper Methods ====================

    private ShipmentRequest createValidRequest() {

        ShipmentRequest request = new ShipmentRequest();

        request.setCustomerId(1L);
        request.setDeliveryAgentId(1L);
        request.setWarehouseId(1L);
        request.setDeliveryDate(LocalDate.now().plusDays(5));
        request.setWeight(new BigDecimal("5.00"));

        PackageRequest packageRequest = new PackageRequest();
        packageRequest.setPackageCount(2);

        request.setPackageEntity(packageRequest);

        return request;
    }

    private Customer createActiveCustomer() {

        Customer customer = new Customer();
        customer.setActive(true);

        return customer;
    }

    private DeliveryAgent createAvailableAgent() {

        DeliveryAgent agent = new DeliveryAgent();

        agent.setId(1L);
        agent.setActive(true);
        agent.setAvailabilityStatus(true);

        return agent;
    }

    private ShipmentStatusUpdateRequest createStatusRequest(
            String status) {

        ShipmentStatusUpdateRequest request =
                new ShipmentStatusUpdateRequest();

        request.setStatus(status);
        request.setLocation("Bengaluru");

        return request;
    }

    private Shipment createShipmentWithStatus(
            ShipmentStatus status) {

        Shipment shipment = new Shipment();

        shipment.setId(1L);
        shipment.setStatus(status);
        shipment.setWarehouseOccupied(
                status == ShipmentStatus.IN_WAREHOUSE);

        return shipment;
    }


    // ==================== Shipment Creation ====================

    // Test 01 - Reject past delivery date

    @Test
    void createShipment_shouldRejectPastDeliveryDate() {

        ShipmentRequest request = createValidRequest();

        request.setDeliveryDate(LocalDate.now().minusDays(1));

        assertThrows(
                InvalidShipmentRequestException.class,
                () -> shipmentService.createShipment(request));

        verifyNoInteractions(
                shipmentRepository,
                customerRepository,
                deliveryAgentRepository,
                warehouseRepository);
    }


    // Test 02 - Reject inactive customer

    @Test
    void createShipment_shouldRejectInactiveCustomer() {

        ShipmentRequest request = createValidRequest();

        Customer customer = new Customer();
        customer.setActive(false);

        when(customerRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(customer));

        assertThrows(
                ShipmentConflictException.class,
                () -> shipmentService.createShipment(request));

        verifyNoInteractions(
                deliveryAgentRepository,
                warehouseRepository,
                shipmentRepository);
    }


    // Test 03 - Reject unavailable delivery agent

    @Test
    void createShipment_shouldRejectUnavailableAgent() {

        ShipmentRequest request = createValidRequest();

        DeliveryAgent agent = createAvailableAgent();
        agent.setAvailabilityStatus(false);

        when(customerRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(createActiveCustomer()));

        when(deliveryAgentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(agent));

        assertThrows(
                ShipmentConflictException.class,
                () -> shipmentService.createShipment(request));

        verifyNoInteractions(warehouseRepository);

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // Test 04 - Reject agent with ongoing shipment

    @Test
    void createShipment_shouldRejectAgentWithOngoingShipment() {

        ShipmentRequest request = createValidRequest();

        when(customerRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(createActiveCustomer()));

        when(deliveryAgentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(createAvailableAgent()));

        when(shipmentRepository
                .existsByDeliveryAgent_IdAndStatusNotIn(
                        eq(1L), anyCollection()))
                .thenReturn(true);

        assertThrows(
                ShipmentConflictException.class,
                () -> shipmentService.createShipment(request));

        verifyNoInteractions(warehouseRepository);

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // Test 05 - Reject insufficient warehouse package capacity

    @Test
    void createShipment_shouldRejectInsufficientPackageCapacity() {

        ShipmentRequest request = createValidRequest();

        Warehouse warehouse = new Warehouse();

        warehouse.setActive(true);
        warehouse.setOperationalStatus(WarehouseStatus.OPEN);
        warehouse.setCapacity(100);
        warehouse.setCurrentOccupancy(99);
        warehouse.setCapacityWeight(new BigDecimal("1000.00"));
        warehouse.setCurrentWeight(new BigDecimal("100.00"));

        when(customerRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(createActiveCustomer()));

        when(deliveryAgentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(createAvailableAgent()));

        when(warehouseRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(warehouse));

        ShipmentConflictException exception = assertThrows(
                ShipmentConflictException.class,
                () -> shipmentService.createShipment(request));

        assertTrue(exception.getMessage()
                .contains("Insufficient warehouse package capacity"));

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // Test 06 - Reject insufficient warehouse weight capacity

    @Test
    void createShipment_shouldRejectInsufficientWeightCapacity() {

        ShipmentRequest request = createValidRequest();

        Warehouse warehouse = new Warehouse();

        warehouse.setActive(true);
        warehouse.setOperationalStatus(WarehouseStatus.OPEN);
        warehouse.setCapacity(100);
        warehouse.setCurrentOccupancy(10);
        warehouse.setCapacityWeight(new BigDecimal("100.00"));
        warehouse.setCurrentWeight(new BigDecimal("98.00"));

        when(customerRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(createActiveCustomer()));

        when(deliveryAgentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(createAvailableAgent()));

        when(warehouseRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(warehouse));

        ShipmentConflictException exception = assertThrows(
                ShipmentConflictException.class,
                () -> shipmentService.createShipment(request));

        assertTrue(exception.getMessage()
                .contains("Insufficient warehouse weight capacity"));

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // ==================== Shipment Lifecycle ====================

    // Test 07 - Reject invalid lifecycle transition

    @Test
    void updateShipmentStatus_shouldRejectInvalidTransition() {

        Shipment shipment =
                createShipmentWithStatus(ShipmentStatus.ORDER_PLACED);

        when(shipmentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(shipment));

        assertThrows(
                InvalidShipmentStatusTransitionException.class,
                () -> shipmentService.updateShipmentStatus(
                        1L, createStatusRequest("DELIVERED")));

        assertEquals(
                ShipmentStatus.ORDER_PLACED,
                shipment.getStatus());

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // Test 08 - Reject terminal shipment modification

    @Test
    void updateShipmentStatus_shouldRejectTerminalShipment() {

        Shipment shipment =
                createShipmentWithStatus(ShipmentStatus.DELIVERED);

        when(shipmentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(shipment));

        assertThrows(
                InvalidShipmentStatusTransitionException.class,
                () -> shipmentService.updateShipmentStatus(
                        1L, createStatusRequest("IN_TRANSIT")));

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // Test 09 - Reject duplicate status update

    @Test
    void updateShipmentStatus_shouldRejectDuplicateStatus() {

        Shipment shipment =
                createShipmentWithStatus(ShipmentStatus.IN_TRANSIT);

        when(shipmentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(shipment));

        assertThrows(
                InvalidShipmentStatusTransitionException.class,
                () -> shipmentService.updateShipmentStatus(
                        1L, createStatusRequest("IN_TRANSIT")));

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // Test 10 - Reject inconsistent warehouse occupancy

    @Test
    void updateShipmentStatus_shouldRejectInvalidOccupancy() {

        Shipment shipment =
                createShipmentWithStatus(ShipmentStatus.IN_WAREHOUSE);

        shipment.setWarehouseOccupied(false);

        when(shipmentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(shipment));

        ShipmentConflictException exception = assertThrows(
                ShipmentConflictException.class,
                () -> shipmentService.updateShipmentStatus(
                        1L, createStatusRequest("IN_TRANSIT")));

        assertTrue(exception.getMessage()
                .contains("warehouse occupancy are inconsistent"));

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // ==================== Payment Protection ====================

    // Test 11 - Reject delivery with unpaid online payment

    @Test
    void updateShipmentStatus_shouldRejectUnpaidOnlineDelivery() {

        Shipment shipment =
                createShipmentWithStatus(
                        ShipmentStatus.OUT_FOR_DELIVERY);

        DeliveryAgent agent = createAvailableAgent();
        agent.setAvailabilityStatus(false);

        shipment.setDeliveryAgent(agent);

        Payment payment = new Payment();

        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setPaymentStatus(PaymentStatus.PENDING);

        shipment.attachPayment(payment);

        when(shipmentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(shipment));

        when(deliveryAgentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(agent));

        ShipmentConflictException exception = assertThrows(
                ShipmentConflictException.class,
                () -> shipmentService.updateShipmentStatus(
                        1L, createStatusRequest("DELIVERED")));

        assertTrue(exception.getMessage()
                .contains("payment is successful"));

        assertEquals(
                ShipmentStatus.OUT_FOR_DELIVERY,
                shipment.getStatus());

        assertEquals(
                PaymentStatus.PENDING,
                payment.getPaymentStatus());

        assertNull(shipment.getDeliveredAt());

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }


    // ==================== Cancellation Protection ====================

    // Test 12 - Reject cancellation after pickup

    @Test
    void deleteShipment_shouldRejectCancellationAfterPickup() {

        Shipment shipment =
                createShipmentWithStatus(ShipmentStatus.PICKED_UP);

        when(shipmentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(shipment));

        assertThrows(
                ShipmentConflictException.class,
                () -> shipmentService.deleteShipment(
                        1L,
                        "Customer requested cancellation",
                        "Bengaluru"));

        assertEquals(
                ShipmentStatus.PICKED_UP,
                shipment.getStatus());

        verify(shipmentRepository, never())
                .saveAndFlush(any(Shipment.class));
    }
    
 // ==================== Successful Shipment Creation ====================

		 // Test 13 - Create shipment successfully
		
		 @Test
		 void createShipment_shouldCreateShipmentSuccessfully() {
		
		     DeliveryAgent agent = createAvailableAgent();
		
		     mockCreationDependencies(agent);
		
		     var response = shipmentService.createShipment(
		             createCompleteRequest(false));
		
		     assertEquals(201, response.getStatusCode().value());
		
		     assertNotNull(response.getBody());
		
		     var data = response.getBody().getData();
		
		     assertNotNull(data);
		     assertNotNull(data.getId());
		
		     assertEquals(
		             ShipmentStatus.ORDER_PLACED,
		             data.getStatus());
		
		     assertTrue(data.getTrackingNo()
		             .matches("CLTS-\\d{8}-[A-F0-9]{12}"));
		
		     assertFalse(agent.isAvailabilityStatus());
		     assertFalse(data.getWarehouseOccupied());
		
		     assertNotNull(data.getPackageEntity());
		     assertNotNull(data.getPayment());
		
		     assertEquals(
		             PaymentStatus.PENDING,
		             data.getPayment().getPaymentStatus());
		
		     assertEquals(1, data.getTrackingHistory().size());
		
		     assertEquals(
		             ShipmentStatus.ORDER_PLACED,
		             data.getTrackingHistory().getFirst().getStatus());
		
		     verify(shipmentRepository)
		             .saveAndFlush(any(Shipment.class));
		 }
		
		
		 // ==================== Shipment Pricing ====================
		
		 // Test 14 - Calculate normal shipment charges
		
		 @Test
		 void createShipment_shouldCalculateNormalCharges() {
		
		     mockCreationDependencies(createAvailableAgent());
		
		     var response = shipmentService.createShipment(
		             createCompleteRequest(false));
		
		     BigDecimal amount = response.getBody()
		             .getData()
		             .getPayment()
		             .getAmount();
		
		     // Base charge 50 + (5 kg * 30) = 200
		
		     assertEquals(new BigDecimal("200.00"), amount);
		 }
		
		
		 // Test 15 - Calculate fragile shipment charges
		
		 @Test
		 void createShipment_shouldCalculateFragileCharges() {
		
		     mockCreationDependencies(createAvailableAgent());
		
		     var response = shipmentService.createShipment(
		             createCompleteRequest(true));
		
		     BigDecimal amount = response.getBody()
		             .getData()
		             .getPayment()
		             .getAmount();
		
		     // Base charge 50 + (5 kg * 30) + 100 = 300
		
		     assertEquals(new BigDecimal("300.00"), amount);
		 }
		
		
		 // ==================== Warehouse Inventory ====================
		
		 // Test 16 - Increase inventory when shipment enters warehouse
		
		 @Test
		 void updateShipmentStatus_shouldIncreaseWarehouseInventory() {
		
		     Shipment shipment = createCompleteShipment(
		             ShipmentStatus.PICKED_UP,
		             PaymentMethod.UPI,
		             PaymentStatus.PENDING);
		
		     Warehouse warehouse = shipment.getWarehouse();
		
		     mockStatusUpdateDependencies(shipment);
		
		     when(warehouseRepository.findByIdForUpdate(1L))
		             .thenReturn(Optional.of(warehouse));
		
		     var response = shipmentService.updateShipmentStatus(
		             1L,
		             createStatusRequest("IN_WAREHOUSE"));
		
		     assertEquals(200, response.getStatusCode().value());
		
		     assertEquals(
		             ShipmentStatus.IN_WAREHOUSE,
		             shipment.getStatus());
		
		     assertEquals(12, warehouse.getCurrentOccupancy());
		
		     assertEquals(
		             new BigDecimal("105.00"),
		             warehouse.getCurrentWeight());
		
		     assertTrue(shipment.getWarehouseOccupied());
		
		     assertFalse(shipment.getDeliveryAgent()
		             .isAvailabilityStatus());
		
		     assertLatestTrackingEvent(
		             shipment,
		             ShipmentStatus.PICKED_UP,
		             ShipmentStatus.IN_WAREHOUSE);
		
		     verify(shipmentRepository).saveAndFlush(shipment);
		 }
		
		
		 // Test 17 - Release inventory when shipment leaves warehouse
		
		 @Test
		 void updateShipmentStatus_shouldReleaseWarehouseInventory() {
		
		     Shipment shipment = createCompleteShipment(
		             ShipmentStatus.IN_WAREHOUSE,
		             PaymentMethod.UPI,
		             PaymentStatus.PENDING);
		
		     Warehouse warehouse = shipment.getWarehouse();
		
		     warehouse.setCurrentOccupancy(12);
		     warehouse.setCurrentWeight(new BigDecimal("105.00"));
		
		     mockStatusUpdateDependencies(shipment);
		
		     when(warehouseRepository.findByIdForUpdate(1L))
		             .thenReturn(Optional.of(warehouse));
		
		     var response = shipmentService.updateShipmentStatus(
		             1L,
		             createStatusRequest("IN_TRANSIT"));
		
		     assertEquals(200, response.getStatusCode().value());
		
		     assertEquals(
		             ShipmentStatus.IN_TRANSIT,
		             shipment.getStatus());
		
		     assertEquals(10, warehouse.getCurrentOccupancy());
		
		     assertEquals(
		             new BigDecimal("100.00"),
		             warehouse.getCurrentWeight());
		
		     assertFalse(shipment.getWarehouseOccupied());
		
		     assertLatestTrackingEvent(
		             shipment,
		             ShipmentStatus.IN_WAREHOUSE,
		             ShipmentStatus.IN_TRANSIT);
		
		     verify(shipmentRepository).saveAndFlush(shipment);
		 }
		
		
		 // ==================== Successful Delivery ====================
		
		 // Test 18 - Settle cash payment and release agent
		
		 @Test
		 void updateShipmentStatus_shouldCompleteCashDelivery() {
		
		     Shipment shipment = createCompleteShipment(
		             ShipmentStatus.OUT_FOR_DELIVERY,
		             PaymentMethod.CASH,
		             PaymentStatus.PENDING);
		
		     mockStatusUpdateDependencies(shipment);
		
		     when(shipmentRepository
		             .existsByDeliveryAgent_IdAndStatusNotIn(
		                     1L, TERMINAL_STATUSES))
		             .thenReturn(false);
		
		     var response = shipmentService.updateShipmentStatus(
		             1L,
		             createStatusRequest("DELIVERED"));
		
		     assertEquals(200, response.getStatusCode().value());
		
		     assertEquals(
		             ShipmentStatus.DELIVERED,
		             shipment.getStatus());
		
		     assertEquals(
		             PaymentStatus.SUCCESS,
		             shipment.getPayment().getPaymentStatus());
		
		     assertNotNull(shipment.getDeliveredAt());
		     assertNotNull(shipment.getPayment().getPaidAt());
		
		     assertEquals(
		             shipment.getDeliveredAt(),
		             shipment.getPayment().getPaidAt());
		
		     assertTrue(shipment.getDeliveryAgent()
		             .isAvailabilityStatus());
		
		     assertLatestTrackingEvent(
		             shipment,
		             ShipmentStatus.OUT_FOR_DELIVERY,
		             ShipmentStatus.DELIVERED);
		
		     InOrder order = inOrder(shipmentRepository);
		
		     order.verify(shipmentRepository).saveAndFlush(shipment);
		
		     order.verify(shipmentRepository)
		             .existsByDeliveryAgent_IdAndStatusNotIn(
		                     1L, TERMINAL_STATUSES);
		
		     order.verify(shipmentRepository).flush();
		 }
		
		
		 // ==================== Successful Cancellation ====================
		
		 // Test 19 - Cancel pending payment
		
		 @Test
		 void cancelShipment_shouldCancelPendingPayment() {
		
		     Shipment shipment = createCompleteShipment(
		             ShipmentStatus.ORDER_PLACED,
		             PaymentMethod.UPI,
		             PaymentStatus.PENDING);
		
		     mockStatusUpdateDependencies(shipment);
		
		     when(shipmentRepository
		             .existsByDeliveryAgent_IdAndStatusNotIn(
		                     1L, TERMINAL_STATUSES))
		             .thenReturn(false);
		
		     ShipmentCancellationRequest request =
		             new ShipmentCancellationRequest();
		
		     request.setCancellationReason("Customer requested cancellation");
		     request.setLocation("Bengaluru");
		
		     var response = shipmentService.cancelShipment(1L, request);
		
		     assertEquals(200, response.getStatusCode().value());
		
		     assertEquals(
		             ShipmentStatus.CANCELLED,
		             shipment.getStatus());
		
		     assertEquals(
		             PaymentStatus.CANCELLED,
		             shipment.getPayment().getPaymentStatus());
		
		     assertNotNull(shipment.getCancelledAt());
		
		     assertEquals(
		             "Customer requested cancellation",
		             shipment.getCancellationReason());
		
		     assertTrue(shipment.getDeliveryAgent()
		             .isAvailabilityStatus());
		
		     assertFalse(shipment.getWarehouseOccupied());
		
		     assertLatestTrackingEvent(
		             shipment,
		             ShipmentStatus.ORDER_PLACED,
		             ShipmentStatus.CANCELLED);
		
		     verify(shipmentRepository).saveAndFlush(shipment);
		     verify(deliveryAgentRepository).flush();
		 }
		
		
		 // Test 20 - Refund successful payment on cancellation
		
		 @Test
		 void cancelShipment_shouldRefundSuccessfulPayment() {
		
		     Shipment shipment = createCompleteShipment(
		             ShipmentStatus.PICKUP_SCHEDULED,
		             PaymentMethod.UPI,
		             PaymentStatus.SUCCESS);
		
		     LocalDateTime paidAt = LocalDateTime.now().minusHours(1);
		
		     shipment.getPayment().setPaidAt(paidAt);
		     shipment.getPayment().setTransactionReference("TXN-TEST-001");
		
		     mockStatusUpdateDependencies(shipment);
		
		     when(shipmentRepository
		             .existsByDeliveryAgent_IdAndStatusNotIn(
		                     1L, TERMINAL_STATUSES))
		             .thenReturn(false);
		
		     ShipmentCancellationRequest request =
		             new ShipmentCancellationRequest();
		
		     request.setCancellationReason("Order cancelled");
		     request.setLocation("Bengaluru");
		
		     var response = shipmentService.cancelShipment(1L, request);
		
		     assertEquals(200, response.getStatusCode().value());
		
		     assertEquals(
		             ShipmentStatus.CANCELLED,
		             shipment.getStatus());
		
		     assertEquals(
		             PaymentStatus.REFUNDED,
		             shipment.getPayment().getPaymentStatus());
		
		     assertEquals(
		             paidAt,
		             shipment.getPayment().getPaidAt());
		
		     assertEquals(
		             "TXN-TEST-001",
		             shipment.getPayment().getTransactionReference());
		
		     assertTrue(shipment.getDeliveryAgent()
		             .isAvailabilityStatus());
		
		     assertLatestTrackingEvent(
		             shipment,
		             ShipmentStatus.PICKUP_SCHEDULED,
		             ShipmentStatus.CANCELLED);
		
		     verify(shipmentRepository).saveAndFlush(shipment);
		     verify(deliveryAgentRepository).flush();
		 }
		
		
		 // ==================== Delivery Agent Reassignment ====================
		
		 // Test 21 - Reassign delivery agent successfully
		
		 @Test
		 void reassignDeliveryAgent_shouldReassignAgentSuccessfully() {
		
		     Shipment shipment = createCompleteShipment(
		             ShipmentStatus.ORDER_PLACED,
		             PaymentMethod.UPI,
		             PaymentStatus.PENDING);
		
		     DeliveryAgent oldAgent = shipment.getDeliveryAgent();
		
		     DeliveryAgent newAgent = createAvailableAgent();
		
		     newAgent.setId(2L);
		     newAgent.setName("New Test Agent");
		
		     when(shipmentRepository.findByIdForUpdate(1L))
		             .thenReturn(Optional.of(shipment));
		
		     when(deliveryAgentRepository.findByIdForUpdate(1L))
		             .thenReturn(Optional.of(oldAgent));
		
		     when(deliveryAgentRepository.findByIdForUpdate(2L))
		             .thenReturn(Optional.of(newAgent));
		
		     when(shipmentRepository
		             .existsByDeliveryAgent_IdAndStatusNotIn(
		                     2L, TERMINAL_STATUSES))
		             .thenReturn(false);
		
		     when(shipmentRepository
		             .existsByDeliveryAgent_IdAndStatusNotIn(
		                     1L, TERMINAL_STATUSES))
		             .thenReturn(false);
		
		     mockShipmentPersistence();
		
		     ShipmentAgentUpdateRequest request =
		             new ShipmentAgentUpdateRequest();
		
		     request.setDeliveryAgentId(2L);
		     request.setLocation("Bengaluru");
		     request.setRemarks("Operational reassignment");
		
		     var response = shipmentService.reassignDeliveryAgent(
		             1L, request);
		
		     assertEquals(200, response.getStatusCode().value());
		
		     assertSame(newAgent, shipment.getDeliveryAgent());
		
		     assertTrue(oldAgent.isAvailabilityStatus());
		     assertFalse(newAgent.isAvailabilityStatus());
		
		     assertEquals(
		             ShipmentStatus.ORDER_PLACED,
		             shipment.getStatus());
		
		     assertLatestTrackingEvent(
		             shipment,
		             ShipmentStatus.ORDER_PLACED,
		             ShipmentStatus.ORDER_PLACED);
		
		     assertTrue(shipment.getTrackingHistory()
		             .getLast()
		             .getRemarks()
		             .contains("Operational reassignment"));
		
		     InOrder order = inOrder(
		             deliveryAgentRepository,
		             shipmentRepository);
		
		     order.verify(deliveryAgentRepository)
		             .findByIdForUpdate(1L);
		
		     order.verify(deliveryAgentRepository)
		             .findByIdForUpdate(2L);
		
		     order.verify(shipmentRepository)
		             .existsByDeliveryAgent_IdAndStatusNotIn(
		                     2L, TERMINAL_STATUSES);
		
		     order.verify(shipmentRepository)
		             .saveAndFlush(shipment);
		
		     order.verify(shipmentRepository)
		             .existsByDeliveryAgent_IdAndStatusNotIn(
		                     1L, TERMINAL_STATUSES);
		
		     order.verify(shipmentRepository).flush();
		 }
		 
 // ==================== Batch 2 Helper Methods ====================

    private static final Set<ShipmentStatus> TERMINAL_STATUSES =
            Set.of(
                    ShipmentStatus.DELIVERED,
                    ShipmentStatus.CANCELLED,
                    ShipmentStatus.RETURNED);


    // Create operational warehouse

    private Warehouse createOperationalWarehouse() {

        Warehouse warehouse = new Warehouse();

        warehouse.setId(1L);
        warehouse.setWarehouseName("Bengaluru Hub");
        warehouse.setWarehouseCode("BLR-HUB-01");
        warehouse.setActive(true);
        warehouse.setOperationalStatus(WarehouseStatus.OPEN);

        warehouse.setCapacity(100);
        warehouse.setCapacityWeight(new BigDecimal("1000.00"));

        warehouse.setCurrentOccupancy(10);
        warehouse.setCurrentWeight(new BigDecimal("100.00"));

        return warehouse;
    }


    // Create complete shipment request

    private ShipmentRequest createCompleteRequest(boolean fragile) {

        ShipmentRequest request = createValidRequest();

        request.setSource("Bengaluru");
        request.setDestination("Hyderabad");

        request.setSenderName("Test Sender");
        request.setSenderContact("9876543210");
        request.setPickupAddress("Test Pickup Address");
        request.setPickupPincode("560001");

        request.setReceiverName("Test Receiver");
        request.setReceiverContact("9876543211");
        request.setDeliveryAddress("Test Delivery Address");
        request.setDeliveryPincode("500001");

        request.setPaymentMethod(PaymentMethod.UPI);

        PackageRequest packageRequest = request.getPackageEntity();

        packageRequest.setPackageType(PackageType.values()[0]);
        packageRequest.setPackageCount(2);
        packageRequest.setFragile(fragile);

        packageRequest.setLength(new BigDecimal("20.00"));
        packageRequest.setWidth(new BigDecimal("15.00"));
        packageRequest.setHeight(new BigDecimal("10.00"));

        packageRequest.setDescription("Test Package");

        return request;
    }


    // Create complete shipment aggregate

    private Shipment createCompleteShipment(
            ShipmentStatus status,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus) {

        Shipment shipment = createShipmentWithStatus(status);

        shipment.setTrackingNo("CLTS-TEST-000000000001");
        shipment.setSource("Bengaluru");
        shipment.setDestination("Hyderabad");
        shipment.setWeight(new BigDecimal("5.00"));
        shipment.setDeliveryDate(LocalDate.now().plusDays(5));

        Customer customer = createActiveCustomer();

        customer.setId(1L);
        customer.setName("Test Customer");

        shipment.setCustomer(customer);

        DeliveryAgent agent = createAvailableAgent();

        agent.setName("Test Agent");
        agent.setAvailabilityStatus(false);

        shipment.setDeliveryAgent(agent);
        shipment.setWarehouse(createOperationalWarehouse());

        PackageEntity packageEntity = new PackageEntity();

        packageEntity.setId(1L);
        packageEntity.setPackageType(PackageType.values()[0]);
        packageEntity.setPackageCount(2);
        packageEntity.setFragile(false);

        packageEntity.setLength(new BigDecimal("20.00"));
        packageEntity.setWidth(new BigDecimal("15.00"));
        packageEntity.setHeight(new BigDecimal("10.00"));

        shipment.attachPackage(packageEntity);

        Payment payment = new Payment();

        payment.setId(1L);
        payment.setAmount(new BigDecimal("200.00"));
        payment.setPaymentMethod(paymentMethod);
        payment.setPaymentStatus(paymentStatus);

        shipment.attachPayment(payment);

        return shipment;
    }


    // Simulate Hibernate persistence

    private void mockShipmentPersistence() {

        when(shipmentRepository.saveAndFlush(any(Shipment.class)))
                .thenAnswer(invocation -> {

                    Shipment shipment = invocation.getArgument(0);

                    LocalDateTime now = LocalDateTime.now();

                    if (shipment.getId() == null) {
                        shipment.setId(1L);
                    }

                    if (shipment.getCreatedAt() == null) {
                        shipment.setCreatedAt(now);
                    }

                    shipment.setUpdatedAt(now);

                    if (shipment.getPackageEntity().getId() == null) {
                        shipment.getPackageEntity().setId(1L);
                    }

                    Payment payment = shipment.getPayment();

                    if (payment.getId() == null) {
                        payment.setId(1L);
                    }

                    if (payment.getCreatedAt() == null) {
                        payment.setCreatedAt(now);
                    }

                    payment.setUpdatedAt(now);

                    long historyId = 1L;

                    for (TrackingHistory history :
                            shipment.getTrackingHistory()) {

                        if (history.getId() == null) {
                            history.setId(historyId);
                        }

                        if (history.getEventTimestamp() == null) {
                            history.setEventTimestamp(now);
                        }

                        historyId++;
                    }

                    return shipment;
                });
    }


    // Mock shipment creation dependencies

    private void mockCreationDependencies(DeliveryAgent agent) {

        Customer customer = createActiveCustomer();

        customer.setId(1L);
        customer.setName("Test Customer");

        when(customerRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(customer));

        when(deliveryAgentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(agent));

        when(warehouseRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(createOperationalWarehouse()));

        mockShipmentPersistence();
    }


    // Mock shipment status update dependencies

    private void mockStatusUpdateDependencies(Shipment shipment) {

        when(shipmentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(shipment));

        when(deliveryAgentRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(shipment.getDeliveryAgent()));

        mockShipmentPersistence();
    }


    // Verify latest tracking event

    private void assertLatestTrackingEvent(
            Shipment shipment,
            ShipmentStatus previousStatus,
            ShipmentStatus currentStatus) {

        assertFalse(shipment.getTrackingHistory().isEmpty());

        TrackingHistory history =
                shipment.getTrackingHistory().getLast();

        assertEquals(previousStatus, history.getPreviousStatus());
        assertEquals(currentStatus, history.getStatus());
        assertSame(shipment, history.getShipment());

        assertNotNull(history.getEventTimestamp());
        assertNotNull(history.getRemarks());
    }
}