package com.courier.logistics.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.courier.logistics.dto.PaymentProcessRequest;
import com.courier.logistics.dto.PaymentResponse;

import com.courier.logistics.entity.Payment;
import com.courier.logistics.entity.Shipment;

import com.courier.logistics.enums.PaymentMethod;
import com.courier.logistics.enums.PaymentStatus;
import com.courier.logistics.enums.ShipmentStatus;

import com.courier.logistics.exception.*;

import com.courier.logistics.repository.PaymentRepository;
import com.courier.logistics.repository.ShipmentRepository;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ShipmentRepository shipmentRepository;

    @InjectMocks
    private PaymentService paymentService;


    // ==================================================
    // Helper Methods
    // ==================================================

    private Payment createPayment(
            PaymentMethod method,
            PaymentStatus status) {

        Shipment shipment = new Shipment();

        shipment.setId(10L);
        shipment.setStatus(ShipmentStatus.IN_TRANSIT);

        Payment payment = new Payment();

        payment.setId(1L);
        payment.setAmount(new BigDecimal("300.00"));
        payment.setPaymentMethod(method);
        payment.setPaymentStatus(status);

        shipment.attachPayment(payment);

        return payment;
    }


    private PaymentProcessRequest createRequest(
            Boolean successful) {

        PaymentProcessRequest request =
                new PaymentProcessRequest();

        request.setSuccessful(successful);

        return request;
    }


    private void mockPaymentLookup(Payment payment) {

        when(paymentRepository.findShipmentIdByPaymentId(1L))
                .thenReturn(Optional.of(10L));

        when(shipmentRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(payment.getShipment()));
    }


    private void mockPaymentPersistence() {

        when(paymentRepository.saveAndFlush(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }


    private void assertPaymentNotSaved() {

        verify(paymentRepository, never())
                .saveAndFlush(any(Payment.class));
    }


    // ==================================================
    // API 1 - Get All Payments
    // ==================================================

    // Test 01 - Fetch all payments successfully

    @Test
    void getAllPayments_shouldReturnPayments() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        when(paymentRepository.findAllByOrderByIdAsc())
                .thenReturn(List.of(payment));

        var response = paymentService.getAllPayments();

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());

        var data = response.getBody().getData();

        assertEquals(1, data.size());
        assertEquals(1L, data.getFirst().getId());
        assertEquals(10L, data.getFirst().getShipmentId());

        assertEquals(
                new BigDecimal("300.00"),
                data.getFirst().getAmount());

        assertEquals(
                PaymentStatus.PENDING,
                data.getFirst().getPaymentStatus());

        verify(paymentRepository).findAllByOrderByIdAsc();
    }


    // Test 02 - Reject empty payment records

    @Test
    void getAllPayments_shouldRejectEmptyRecords() {

        when(paymentRepository.findAllByOrderByIdAsc())
                .thenReturn(List.of());

        assertThrows(
                NoPaymentFoundException.class,
                () -> paymentService.getAllPayments());
    }


    // ==================================================
    // API 2 - Get Payment By ID
    // ==================================================

    // Test 03 - Fetch payment successfully

    @Test
    void getPaymentById_shouldReturnPayment() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        when(paymentRepository.findById(1L))
                .thenReturn(Optional.of(payment));

        var response = paymentService.getPaymentById(1L);

        assertEquals(200, response.getStatusCode().value());

        PaymentResponse data = response.getBody().getData();

        assertEquals(1L, data.getId());
        assertEquals(10L, data.getShipmentId());
        assertEquals(PaymentMethod.UPI, data.getPaymentMethod());

        verify(paymentRepository).findById(1L);
    }


    // Test 04 - Reject nonexistent payment ID

    @Test
    void getPaymentById_shouldRejectMissingPayment() {

        when(paymentRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IdNotFoundException.class,
                () -> paymentService.getPaymentById(99L));
    }


    // ==================================================
    // API 3 - Get Payment By Shipment ID
    // ==================================================

    // Test 05 - Fetch payment by shipment ID

    @Test
    void getPaymentByShipmentId_shouldReturnPayment() {

        Payment payment = createPayment(
                PaymentMethod.CARD,
                PaymentStatus.PENDING);

        when(paymentRepository.findByShipment_Id(10L))
                .thenReturn(Optional.of(payment));

        var response =
                paymentService.getPaymentByShipmentId(10L);

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                10L,
                response.getBody().getData().getShipmentId());

        assertEquals(
                PaymentMethod.CARD,
                response.getBody().getData().getPaymentMethod());
    }


    // ==================================================
    // API 4 - Get Payments By Status
    // ==================================================

    // Test 06 - Fetch payments by status

    @Test
    void getPaymentsByStatus_shouldReturnMatchingPayments() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        when(paymentRepository
                .findByPaymentStatusOrderByIdAsc(
                        PaymentStatus.PENDING))
                .thenReturn(List.of(payment));

        var response = paymentService.getPaymentsByStatus(
                PaymentStatus.PENDING);

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                1,
                response.getBody().getData().size());

        assertEquals(
                PaymentStatus.PENDING,
                response.getBody().getData()
                        .getFirst().getPaymentStatus());
    }


    // Test 07 - Reject empty status results

    @Test
    void getPaymentsByStatus_shouldRejectEmptyResults() {

        when(paymentRepository
                .findByPaymentStatusOrderByIdAsc(
                        PaymentStatus.REFUNDED))
                .thenReturn(List.of());

        assertThrows(
                NoPaymentFoundException.class,
                () -> paymentService.getPaymentsByStatus(
                        PaymentStatus.REFUNDED));
    }


    // ==================================================
    // API 5 - Pagination and Sorting
    // ==================================================

    // Test 08 - Verify pagination and secondary sorting

    @Test
    void getPaymentsWithPagination_shouldReturnPage() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        Sort sort = Sort.by(Sort.Direction.DESC, "amount")
                .and(Sort.by(Sort.Direction.ASC, "id"));

        PageRequest pageable = PageRequest.of(0, 5, sort);

        Page<Payment> paymentPage =
                new PageImpl<>(List.of(payment), pageable, 1);

        when(paymentRepository.findAll(pageable))
                .thenReturn(paymentPage);

        var response = paymentService.getPaymentsWithPagination(
                0, 5, "amount", "desc");

        assertEquals(200, response.getStatusCode().value());

        Page<PaymentResponse> data =
                response.getBody().getData();

        assertEquals(1L, data.getTotalElements());
        assertEquals(1, data.getTotalPages());
        assertEquals(0, data.getNumber());
        assertEquals(5, data.getSize());
        assertEquals(sort, data.getSort());

        verify(paymentRepository).findAll(pageable);
    }


    // Test 09 - Reject invalid page number and size

    @Test
    void getPaymentsWithPagination_shouldRejectInvalidPage() {

        assertAll(

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService
                                .getPaymentsWithPagination(
                                        -1, 5, "id", "asc")),

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService
                                .getPaymentsWithPagination(
                                        0, 0, "id", "asc")),

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService
                                .getPaymentsWithPagination(
                                        0, 101, "id", "asc"))
        );

        verifyNoInteractions(paymentRepository);
    }


    // Test 10 - Reject invalid sorting parameters

    @Test
    void getPaymentsWithPagination_shouldRejectInvalidSorting() {

        assertAll(

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService
                                .getPaymentsWithPagination(
                                        0, 5, "invalidField", "asc")),

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService
                                .getPaymentsWithPagination(
                                        0, 5, "id", "invalid")),

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService
                                .getPaymentsWithPagination(
                                        0, 5, "", "asc"))
        );

        verifyNoInteractions(paymentRepository);
    }


    // ==================================================
    // API 6 - Successful Payment Processing and Retry
    // ==================================================

    // Test 11 - Process online payment successfully

    @Test
    void processPayment_shouldCompleteOnlinePayment() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        mockPaymentLookup(payment);
        mockPaymentPersistence();

        var response = paymentService.processPayment(
                1L, createRequest(true));

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                "Payment completed successfully",
                response.getBody().getMessage());

        assertEquals(
                PaymentStatus.SUCCESS,
                payment.getPaymentStatus());

        assertNotNull(payment.getTransactionReference());
        assertNotNull(payment.getPaidAt());

        assertTrue(payment.getTransactionReference().matches(
                "TXN-[A-F0-9]{8}-[A-F0-9]{4}-[A-F0-9]{4}-"
                + "[A-F0-9]{4}-[A-F0-9]{12}"));

        assertEquals(
                ShipmentStatus.IN_TRANSIT,
                payment.getShipment().getStatus());

        assertEquals(
                new BigDecimal("300.00"),
                payment.getAmount());

        assertEquals(
                payment.getTransactionReference(),
                response.getBody().getData()
                        .getTransactionReference());

        // Verify shipment-first locking sequence

        InOrder order = inOrder(
                paymentRepository,
                shipmentRepository);

        order.verify(paymentRepository)
                .findShipmentIdByPaymentId(1L);

        order.verify(shipmentRepository)
                .findByIdForUpdate(10L);

        order.verify(paymentRepository)
                .saveAndFlush(payment);

        verify(paymentRepository, never()).findById(1L);
    }


    // Test 12 - Process unsuccessful payment

    @Test
    void processPayment_shouldMarkPaymentFailed() {

        Payment payment = createPayment(
                PaymentMethod.CARD,
                PaymentStatus.PENDING);

        mockPaymentLookup(payment);
        mockPaymentPersistence();

        var response = paymentService.processPayment(
                1L, createRequest(false));

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                "Payment failed",
                response.getBody().getMessage());

        assertEquals(
                PaymentStatus.FAILED,
                payment.getPaymentStatus());

        assertNull(payment.getTransactionReference());
        assertNull(payment.getPaidAt());

        verify(paymentRepository).saveAndFlush(payment);
    }


    // Test 13 - Retry failed payment successfully

    @Test
    void processPayment_shouldRetryFailedPaymentSuccessfully() {

        Payment payment = createPayment(
                PaymentMethod.NET_BANKING,
                PaymentStatus.FAILED);

        mockPaymentLookup(payment);
        mockPaymentPersistence();

        var response = paymentService.processPayment(
                1L, createRequest(true));

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                "Payment retry completed successfully",
                response.getBody().getMessage());

        assertEquals(
                PaymentStatus.SUCCESS,
                payment.getPaymentStatus());

        assertNotNull(payment.getTransactionReference());
        assertNotNull(payment.getPaidAt());

        verify(paymentRepository).saveAndFlush(payment);
    }


    // Test 14 - Failed payment retry

    @Test
    void processPayment_shouldHandleFailedRetry() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.FAILED);

        mockPaymentLookup(payment);
        mockPaymentPersistence();

        var response = paymentService.processPayment(
                1L, createRequest(false));

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                "Payment retry failed",
                response.getBody().getMessage());

        assertEquals(
                PaymentStatus.FAILED,
                payment.getPaymentStatus());

        assertNull(payment.getTransactionReference());
        assertNull(payment.getPaidAt());

        verify(paymentRepository).saveAndFlush(payment);
    }


    // ==================================================
    // Payment Request Validation
    // ==================================================

    // Test 15 - Reject invalid payment ID

    @Test
    void processPayment_shouldRejectInvalidId() {

        assertAll(

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService.processPayment(
                                null, createRequest(true))),

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService.processPayment(
                                0L, createRequest(true))),

                () -> assertThrows(
                        InvalidPaymentRequestException.class,
                        () -> paymentService.processPayment(
                                -1L, createRequest(true)))
        );

        verifyNoInteractions(
                paymentRepository,
                shipmentRepository);
    }


    // Test 16 - Reject null request

    @Test
    void processPayment_shouldRejectNullRequest() {

        assertThrows(
                InvalidPaymentRequestException.class,
                () -> paymentService.processPayment(1L, null));

        verifyNoInteractions(
                paymentRepository,
                shipmentRepository);
    }


    // Test 17 - Reject missing payment outcome

    @Test
    void processPayment_shouldRejectMissingOutcome() {

        assertThrows(
                InvalidPaymentRequestException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(null)));

        verifyNoInteractions(
                paymentRepository,
                shipmentRepository);
    }


    // ==================================================
    // Payment and Shipment Association
    // ==================================================

    // Test 18 - Reject missing payment

    @Test
    void processPayment_shouldRejectMissingPayment() {

        when(paymentRepository.findShipmentIdByPaymentId(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                NoPaymentFoundException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        verifyNoInteractions(shipmentRepository);

        assertPaymentNotSaved();
    }


    // Test 19 - Reject missing shipment

    @Test
    void processPayment_shouldRejectMissingShipment() {

        when(paymentRepository.findShipmentIdByPaymentId(1L))
                .thenReturn(Optional.of(10L));

        when(shipmentRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.empty());

        assertThrows(
                ShipmentNotFoundException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        assertPaymentNotSaved();
    }


    // Test 20 - Reject inconsistent payment association

    @Test
    void processPayment_shouldRejectInconsistentAssociation() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        payment.setId(99L);

        mockPaymentLookup(payment);

        PaymentConflictException exception = assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        assertTrue(exception.getMessage()
                .contains("association is inconsistent"));

        assertEquals(
                PaymentStatus.PENDING,
                payment.getPaymentStatus());

        assertPaymentNotSaved();
    }


    // ==================================================
    // Shipment Lifecycle Protection
    // ==================================================

    // Tests 21-24 - Reject prohibited shipment statuses

    @ParameterizedTest
    @EnumSource(
            value = ShipmentStatus.class,
            names = {
                    "DELIVERED",
                    "CANCELLED",
                    "RETURN_IN_TRANSIT",
                    "RETURNED"
            })
    void processPayment_shouldRejectProhibitedShipmentStatus(
            ShipmentStatus shipmentStatus) {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        payment.getShipment().setStatus(shipmentStatus);

        mockPaymentLookup(payment);

        PaymentConflictException exception = assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        assertTrue(exception.getMessage()
                .contains("Payment processing is not allowed"));

        assertEquals(
                PaymentStatus.PENDING,
                payment.getPaymentStatus());

        assertNull(payment.getTransactionReference());
        assertNull(payment.getPaidAt());

        assertPaymentNotSaved();
    }


    // ==================================================
    // Payment Method and Status Protection
    // ==================================================

    // Test 25 - Reject manual CASH payment processing

    @Test
    void processPayment_shouldRejectCashPayment() {

        Payment payment = createPayment(
                PaymentMethod.CASH,
                PaymentStatus.PENDING);

        mockPaymentLookup(payment);

        PaymentConflictException exception = assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        assertTrue(exception.getMessage()
                .contains("CASH payment can only be collected"));

        assertEquals(
                PaymentStatus.PENDING,
                payment.getPaymentStatus());

        assertPaymentNotSaved();
    }


    // Tests 26-28 - Reject completed or closed payments

    @ParameterizedTest
    @EnumSource(
            value = PaymentStatus.class,
            names = {
                    "SUCCESS",
                    "CANCELLED",
                    "REFUNDED"
            })
    void processPayment_shouldRejectClosedPayment(
            PaymentStatus paymentStatus) {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                paymentStatus);

        mockPaymentLookup(payment);

        assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        assertEquals(
                paymentStatus,
                payment.getPaymentStatus());

        assertPaymentNotSaved();
    }


    // ==================================================
    // Payment Data Integrity
    // ==================================================

    // Test 29 - Reject invalid payment amount

    @Test
    void processPayment_shouldRejectInvalidAmount() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        mockPaymentLookup(payment);

        payment.setAmount(BigDecimal.ZERO);

        assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        payment.setAmount(new BigDecimal("-100.00"));

        assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        payment.setAmount(null);

        assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        assertEquals(
                PaymentStatus.PENDING,
                payment.getPaymentStatus());

        assertPaymentNotSaved();
    }


    // Test 30 - Reject inconsistent transaction reference

    @Test
    void processPayment_shouldRejectExistingTransactionReference() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.PENDING);

        payment.setTransactionReference("TXN-EXISTING-001");

        mockPaymentLookup(payment);

        PaymentConflictException exception = assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        assertTrue(exception.getMessage()
                .contains("inconsistent transaction details"));

        assertEquals(
                "TXN-EXISTING-001",
                payment.getTransactionReference());

        assertEquals(
                PaymentStatus.PENDING,
                payment.getPaymentStatus());

        assertPaymentNotSaved();
    }


    // Test 31 - Reject inconsistent payment timestamp

    @Test
    void processPayment_shouldRejectExistingPaidAt() {

        Payment payment = createPayment(
                PaymentMethod.UPI,
                PaymentStatus.FAILED);

        LocalDateTime paidAt =
                LocalDateTime.now().minusHours(1);

        payment.setPaidAt(paidAt);

        mockPaymentLookup(payment);

        PaymentConflictException exception = assertThrows(
                PaymentConflictException.class,
                () -> paymentService.processPayment(
                        1L, createRequest(true)));

        assertTrue(exception.getMessage()
                .contains("inconsistent transaction details"));

        assertEquals(paidAt, payment.getPaidAt());

        assertEquals(
                PaymentStatus.FAILED,
                payment.getPaymentStatus());

        assertPaymentNotSaved();
    }
}