package com.courier.logistics.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.dto.PaymentProcessRequest;
import com.courier.logistics.dto.PaymentResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.entity.Payment;
import com.courier.logistics.entity.Shipment;
import com.courier.logistics.enums.PaymentMethod;
import com.courier.logistics.enums.PaymentStatus;
import com.courier.logistics.enums.ShipmentStatus;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.exception.IdNotFoundException;
import com.courier.logistics.exception.InvalidPaymentRequestException;
import com.courier.logistics.exception.NoPaymentFoundException;
import com.courier.logistics.exception.PaymentConflictException;
import com.courier.logistics.exception.ShipmentNotFoundException;
import com.courier.logistics.repository.PaymentRepository;
import com.courier.logistics.repository.ShipmentRepository;

import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.BusinessProfileSecurityService;
import com.courier.logistics.security.ShipmentAccessPolicy;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ShipmentRepository shipmentRepository;
    private final ShipmentAccessPolicy shipmentAccessPolicy;
    private final BusinessProfileSecurityService businessProfileSecurityService;

    // Simulation must be explicitly enabled in a development/test environment.
    @Value("${courier.payment.simulation.enabled:false}")
    private boolean paymentSimulationEnabled;

    // ==================================================
    // Helper Method 1 - Convert Payment to PaymentResponse
    // ==================================================

    private PaymentResponse convertToPaymentResponse(
            Payment payment) {

        PaymentResponse response = new PaymentResponse();

        response.setId(payment.getId());

        response.setShipmentId(
                payment.getShipment().getId());

        response.setAmount(payment.getAmount());

        response.setPaymentMethod(
                payment.getPaymentMethod());

        response.setPaymentStatus(
                payment.getPaymentStatus());

        response.setTransactionReference(
                payment.getTransactionReference());

        response.setPaidAt(payment.getPaidAt());

        response.setCreatedAt(payment.getCreatedAt());

        response.setUpdatedAt(payment.getUpdatedAt());

        return response;
    }


    // ==================================================
    // Helper Method 2 - Build Standard API Response
    // ==================================================

    private <T> ResponseEntity<ResponseStructure<T>>
            buildResponse(
                    HttpStatus status,
                    String message,
                    T data) {

        ResponseStructure<T> structure =
                new ResponseStructure<>();

        structure.setStatusCode(status.value());
        structure.setMessage(message);
        structure.setData(data);

        return ResponseEntity
                .status(status)
                .body(structure);
    }
    
    // ==================================================
    // Helper Method 3 - Common ID validation helper
    // ==================================================
	    private void validateId(Long id, String fieldName) {
	
	        if (id == null || id <= 0) {
	
	            throw new InvalidPaymentRequestException(
	                    fieldName + " must be greater than zero");
	        }
	    }

    // ==================================================
   // Helper Method 4 - Allowed sorting fields
   // ==================================================
		 	    
	    private static final Set<String> ALLOWED_SORT_FIELDS =
	            Set.of(
	                    "id",
	                    "amount",
	                    "paymentMethod",
	                    "paymentStatus",
	                    "paidAt",
	                    "createdAt",
	                    "updatedAt"
	            );
	    

	// Helper Method 5 - Pagination validation helper
	    private void validatePaginationParameters(
	            int page,
	            int size,
	            String sortBy,
	            String direction) {

	        // Validate page number

	        if (page < 0) {

	            throw new InvalidPaymentRequestException(
	                    "Page number must be greater than or equal to zero");
	        }

	        // Validate page size

	        if (size < 1 || size > 100) {

	            throw new InvalidPaymentRequestException(
	                    "Page size must be between 1 and 100");
	        }

	        // Validate sorting field

	        if (sortBy == null || sortBy.isBlank()) {

	            throw new InvalidPaymentRequestException(
	                    "Sorting field is required");
	        }

	        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {

	            throw new InvalidPaymentRequestException(
	                    "Invalid sorting field: " + sortBy);
	        }

	        // Validate sorting direction

	        if (direction == null ||
	                (!direction.equalsIgnoreCase("asc") &&
	                 !direction.equalsIgnoreCase("desc"))) {

	            throw new InvalidPaymentRequestException(
	                    "Sorting direction must be asc or desc");
	        }
	    }
	    

	 // 6.  Validate Shipment eligibility for payment processing

	    private void validateShipmentForPayment(
	            Shipment shipment) {

	        ShipmentStatus status = shipment.getStatus();

	        if (status == null) {

	            throw new PaymentConflictException(
	                    "Shipment status is not available");
	        }

	        switch (status) {

	            case ORDER_PLACED,
	                 PICKUP_SCHEDULED,
	                 PICKED_UP,
	                 IN_WAREHOUSE,
	                 IN_TRANSIT,
	                 OUT_FOR_DELIVERY,
	                 DELIVERY_FAILED -> {
	                // Payment processing is allowed
	            }

	            case DELIVERED,
	                 CANCELLED,
	                 RETURN_IN_TRANSIT,
	                 RETURNED -> {

	                throw new PaymentConflictException(
	                        "Payment processing is not allowed "
	                        + "for shipment status: " + status);
	            }
	        }
	    }
	    
	 // 7. Validate Payment method

	    private void validatePaymentMethod(Payment payment) {

	        PaymentMethod method = payment.getPaymentMethod();

	        if (method == null) {

	            throw new PaymentConflictException(
	                    "Payment method is not available");
	        }

	        switch (method) {

	            case UPI, CARD, NET_BANKING -> {
	                // Online payment processing is allowed
	            }

	            case CASH -> {

	                throw new PaymentConflictException(
	                        "CASH payment can only be collected "
	                        + "during successful shipment delivery");
	            }
	        }
	    }
	    
	 // 8. Validate Payment status

	    private void validatePaymentStatus(Payment payment) {

	        PaymentStatus status = payment.getPaymentStatus();

	        if (status == null) {

	            throw new PaymentConflictException(
	                    "Payment status is not available");
	        }

	        switch (status) {

	            case PENDING, FAILED -> {
	                // Initial processing or retry is allowed
	            }

	            case SUCCESS -> {

	                throw new PaymentConflictException(
	                        "Payment has already been completed successfully");
	            }

	            case CANCELLED -> {

	                throw new PaymentConflictException(
	                        "Cancelled payment cannot be processed");
	            }

	            case REFUNDED -> {

	                throw new PaymentConflictException(
	                        "Refunded payment cannot be processed again");
	            }
	        }
	    }

	 // 9. Validate Payment data integrity

	    private void validatePaymentData(Payment payment) {

	        if (payment.getAmount() == null ||
	                payment.getAmount().signum() <= 0) {

	            throw new PaymentConflictException(
	                    "Payment amount must be greater than zero");
	        }

	        if (payment.getTransactionReference() != null ||
	                payment.getPaidAt() != null) {

	            throw new PaymentConflictException(
	                    "Payment contains inconsistent transaction details");
	        }
	    }	    
	    
	 // 10. Generate unique transaction reference

	    private String generateTransactionReference() {

	        return "TXN-" + UUID.randomUUID()
	                .toString()
	                .toUpperCase(java.util.Locale.ROOT);
	    }
	    
	    
	 // 11. Execute simulated online payment

	    private void executeSimulatedPayment(
	            Payment payment,
	            boolean successful) {

	        if (successful) {

	            payment.setPaymentStatus(PaymentStatus.SUCCESS);

	            payment.setTransactionReference(
	                    generateTransactionReference());

	            payment.setPaidAt(LocalDateTime.now());

	        } else {

	            payment.setPaymentStatus(PaymentStatus.FAILED);

	            payment.setTransactionReference(null);

	            payment.setPaidAt(null);
	        }
	    }	    
	    
    // ==================================================
    // API 1 - Get All Payments
    // ==================================================

    @Transactional(readOnly = true)
    public ResponseEntity<
            ResponseStructure<List<PaymentResponse>>>
            getAllPayments() {

        // 1. Fetch all payment records

        List<Payment> payments =
                paymentRepository.findAllByOrderByIdAsc();


        // 2. Validate payment records

        if (payments.isEmpty()) {

            throw new NoPaymentFoundException(
                    "No payment records found");
        }


        // 3. Convert entities into response DTOs

        List<PaymentResponse> responses = payments
                .stream()
                .map(this::convertToPaymentResponse)
                .toList();


        // 4. Return response

        return buildResponse(
                HttpStatus.OK,
                "Payments fetched successfully",
                responses);
    }


    // ==================================================
    // API 2 - Get Payment By ID
    // ==================================================

    @Transactional(readOnly = true)
    public ResponseEntity<
            ResponseStructure<PaymentResponse>>
            getPaymentById(Long id) {

        // 1. Fetch payment by ID

        Payment payment = paymentRepository
                .findById(id)
                .orElseThrow(() ->
                        new IdNotFoundException(
                                "Payment not found with ID: "
                                + id));


        // 2. Convert entity into response DTO

        PaymentResponse response =
                convertToPaymentResponse(payment);


        // 3. Return response

        return buildResponse(
                HttpStatus.OK,
                "Payment fetched successfully",
                response);
    }
    
    // ==================================================
    // API 3 - Get Payment By Shipment ID
    // ==================================================
 
    
    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<PaymentResponse>>
            getPaymentByShipmentId(Long shipmentId) {

        validateId(shipmentId, "Shipment ID");

        Payment payment = paymentRepository
                .findByShipment_Id(shipmentId)
                .orElseThrow(() -> new NoPaymentFoundException(
                        "Payment not found for shipment ID: "
                                + shipmentId));

        return buildResponse(
                HttpStatus.OK,
                "Payment fetched successfully",
                convertToPaymentResponse(payment));
    }
    
    
    // ==================================================
    // API 4 - Get Payments By Status
    // ==================================================
	    @Transactional(readOnly = true)
	    public ResponseEntity<ResponseStructure<List<PaymentResponse>>>
	            getPaymentsByStatus(PaymentStatus paymentStatus) {
	
	        if (paymentStatus == null) {
	
	            throw new InvalidPaymentRequestException(
	                    "Payment status is required");
	        }
	
	        List<Payment> payments = paymentRepository
	                .findByPaymentStatusOrderByIdAsc(paymentStatus);
	
	        if (payments.isEmpty()) {
	
	            throw new NoPaymentFoundException(
	                    "No payments found with status: "
	                            + paymentStatus);
	        }
	
	        List<PaymentResponse> responses = payments.stream()
	                .map(this::convertToPaymentResponse)
	                .toList();
	
	        return buildResponse(
	                HttpStatus.OK,
	                "Payments fetched successfully",
	                responses);
	    }
    
    
    
    // ==================================================
    // API 5 - Payment Pagination and Sorting
    // ==================================================

	    @Transactional(readOnly = true)
	    public ResponseEntity<ResponseStructure<Page<PaymentResponse>>>
	            getPaymentsWithPagination(
	                    int page,
	                    int size,
	                    String sortBy,
	                    String direction) {

	        // 1. Validate request parameters

	        validatePaginationParameters(
	                page,
	                size,
	                sortBy,
	                direction);

	        // 2. Determine sorting direction

	        Sort.Direction sortDirection =
	                direction.equalsIgnoreCase("asc")
	                        ? Sort.Direction.ASC
	                        : Sort.Direction.DESC;

	        // 3. Create sorting configuration

	        Sort sort = Sort.by(sortDirection, sortBy);

	        // 4. Add secondary sorting for consistent results

	        if (!sortBy.equals("id")) {

	            sort = sort.and(
	                    Sort.by(Sort.Direction.ASC, "id"));
	        }

	        // 5. Create pageable object

	        Pageable pageable = PageRequest.of(
	                page,
	                size,
	                sort);

	        // 6. Fetch paginated payment records

	        Page<Payment> paymentPage =
	                paymentRepository.findAll(pageable);

	        // 7. Convert entities into response DTOs

	        Page<PaymentResponse> responsePage =
	                paymentPage.map(this::convertToPaymentResponse);

	        // 8. Return response

	        return buildResponse(
	                HttpStatus.OK,
	                "Payments fetched successfully",
	                responsePage);
	    }
    
    
    
    // ==================================================
    // API 6 - Payment Processing and Retry
    // ==================================================
 

	    @Transactional(isolation = Isolation.READ_COMMITTED)
	    public ResponseEntity<ResponseStructure<PaymentResponse>>
	            processPayment(
	                    Long id,
	                    PaymentProcessRequest request) {

        return executePaymentProcessing(id, request, null);
    }


    private ResponseEntity<ResponseStructure<PaymentResponse>>
            executePaymentProcessing(
                    Long id,
                    PaymentProcessRequest request,
                    AccountPrincipal principal) {

	        // 1. Validate Payment ID

	        validateId(id, "Payment ID");


	        // 2. Validate request

	        if (request == null ||
	                request.getSuccessful() == null) {

	            throw new InvalidPaymentRequestException(
	                    "Payment outcome is required");
	        }


	        // 3. Retrieve associated Shipment ID
	        // Do not load Payment entity before Shipment locking

	        Long shipmentId = paymentRepository
	                .findShipmentIdByPaymentId(id)
	                .orElseThrow(() -> new NoPaymentFoundException(
	                        principal == null
                                ? "Payment not found with ID: " + id
                                : "Payment not found"));


	        // 4. Acquire pessimistic write lock on Shipment

	        Shipment shipment = shipmentRepository
	                .findByIdForUpdate(shipmentId)
	                .orElseThrow(() -> principal == null
                        ? new ShipmentNotFoundException(
                                "Shipment not found with ID: " + shipmentId)
                        : new NoPaymentFoundException("Payment not found"));


        // Ownership must be checked after the shipment write lock is acquired.
        if (principal != null) {

            requirePaymentOwnership(shipment, principal);

            businessProfileSecurityService
                    .validateLockedSelfAccount(principal);
        }


	        // 5. Retrieve Payment from locked Shipment

	        Payment payment = shipment.getPayment();

	        if (payment == null ||
	                !id.equals(payment.getId())) {

	            throw new PaymentConflictException(
	                    "Payment and shipment association is inconsistent");
	        }


	        // 6. Validate Shipment lifecycle

	        validateShipmentForPayment(shipment);


	        // 7. Validate Payment method

	        validatePaymentMethod(payment);


	        // 8. Validate current Payment status

	        validatePaymentStatus(payment);


	        // 9. Validate Payment data integrity

	        validatePaymentData(payment);


	        // 10. Identify initial payment or retry

	        boolean retry =
	                payment.getPaymentStatus() == PaymentStatus.FAILED;


	        // 11. Execute simulated payment

	        boolean successful = request.getSuccessful();

	        executeSimulatedPayment(payment, successful);


	        // 12. Persist Payment changes

	        Payment updatedPayment =
	                paymentRepository.saveAndFlush(payment);


	        // 13. Prepare response message

	        String message;

	        if (successful) {

	            message = retry
	                    ? "Payment retry completed successfully"
	                    : "Payment completed successfully";

	        } else {

	            message = retry
	                    ? "Payment retry failed"
	                    : "Payment failed";
	        }


	        // 14. Return response

	        return buildResponse(
	                HttpStatus.OK,
	                message,
	                convertToPaymentResponse(updatedPayment));
	    }
    
    

    // ==================================================
    // Payment authorization
    // ==================================================

    // 1. Get authorized payment by ID

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<PaymentResponse>>
            getAuthorizedPaymentById(
                    Long id,
                    AccountPrincipal principal) {

        requirePaymentRole(principal);

        if (shipmentAccessPolicy.isStaff(principal)) {
            return getPaymentById(id);
        }

        validateId(id, "Payment ID");

        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() ->
                        new NoPaymentFoundException("Payment not found"));

        requirePaymentOwnership(payment.getShipment(), principal);

        return buildResponse(
                HttpStatus.OK,
                "Payment fetched successfully",
                convertToPaymentResponse(payment));
    }


    // 2. Get authorized payment by shipment ID

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<PaymentResponse>>
            getAuthorizedPaymentByShipmentId(
                    Long shipmentId,
                    AccountPrincipal principal) {

        requirePaymentRole(principal);

        if (shipmentAccessPolicy.isStaff(principal)) {
            return getPaymentByShipmentId(shipmentId);
        }

        validateId(shipmentId, "Shipment ID");

        Payment payment = paymentRepository
                .findByShipment_Id(shipmentId)
                .orElseThrow(() ->
                        new NoPaymentFoundException("Payment not found"));

        requirePaymentOwnership(payment.getShipment(), principal);

        return buildResponse(
                HttpStatus.OK,
                "Payment fetched successfully",
                convertToPaymentResponse(payment));
    }


    // 3. Process an explicitly enabled simulated payment

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseEntity<ResponseStructure<PaymentResponse>>
            processAuthorizedPayment(
                    Long id,
                    PaymentProcessRequest request,
                    AccountPrincipal principal) {

        requirePaymentRole(principal);

        if (!paymentSimulationEnabled) {

            throw new AccessDeniedException(
                    "Simulated payment processing is disabled");
        }

        if (shipmentAccessPolicy.isStaff(principal)) {

            return processPayment(id, request);
        }

        // Serialize account lifecycle changes before shipment locking.
        businessProfileSecurityService.lockAccountManagement();

        return executePaymentProcessing(id, request, principal);
    }


    // 4. Reject delivery agents and other unauthorized principals.

    private void requirePaymentRole(AccountPrincipal principal) {

        UserRole role = shipmentAccessPolicy.requireBusinessRole(principal);

        if (!shipmentAccessPolicy.isStaff(principal)
                && role != UserRole.CUSTOMER) {

            throw new AccessDeniedException("Access denied");
        }
    }


    // 5. Use a generic 404 to avoid exposing another customer's payment.

    private void requirePaymentOwnership(
            Shipment shipment,
            AccountPrincipal principal) {

        try {

            shipmentAccessPolicy.requireShipmentAccess(shipment, principal);

        } catch (ShipmentNotFoundException ex) {

            throw new NoPaymentFoundException("Payment not found");
        }
    }
}
