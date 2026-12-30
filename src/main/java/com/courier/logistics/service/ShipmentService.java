package com.courier.logistics.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.access.AccessDeniedException;
import com.courier.logistics.security.BusinessProfileSecurityService;

import com.courier.logistics.enums.UserRole;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.ShipmentAccessPolicy;

import com.courier.logistics.dto.PackageRequest;
import com.courier.logistics.dto.PackageResponse;
import com.courier.logistics.dto.PackageUpdateRequest;
import com.courier.logistics.dto.PaymentResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.dto.ShipmentAgentUpdateRequest;
import com.courier.logistics.dto.ShipmentCancellationRequest;
import com.courier.logistics.dto.ShipmentDestinationUpdateRequest;
import com.courier.logistics.dto.ShipmentDetailsUpdateRequest;
import com.courier.logistics.dto.ShipmentRequest;
import com.courier.logistics.dto.ShipmentResponse;
import com.courier.logistics.dto.ShipmentStatusUpdateRequest;
import com.courier.logistics.dto.ShipmentWarehouseUpdateRequest;
import com.courier.logistics.dto.TrackingHistoryResponse;
import com.courier.logistics.entity.Customer;
import com.courier.logistics.entity.DeliveryAgent;
import com.courier.logistics.entity.PackageEntity;
import com.courier.logistics.entity.Payment;
import com.courier.logistics.entity.Shipment;
import com.courier.logistics.entity.TrackingHistory;
import com.courier.logistics.entity.Warehouse;
import com.courier.logistics.enums.PackageType;
import com.courier.logistics.enums.PaymentMethod;
import com.courier.logistics.enums.PaymentStatus;
import com.courier.logistics.enums.ShipmentStatus;
import com.courier.logistics.enums.WarehouseStatus;
import com.courier.logistics.exception.IdNotFoundException;
import com.courier.logistics.exception.InvalidShipmentRequestException;
import com.courier.logistics.exception.InvalidShipmentStatusException;
import com.courier.logistics.exception.InvalidShipmentStatusTransitionException;
import com.courier.logistics.exception.ShipmentConflictException;
import com.courier.logistics.exception.ShipmentNotFoundException;
import com.courier.logistics.exception.WarehouseNotFoundException;
import com.courier.logistics.repository.CustomerRepository;
import com.courier.logistics.repository.DeliveryAgentRepository;
import com.courier.logistics.repository.ShipmentRepository;
import com.courier.logistics.repository.WarehouseRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ShipmentService {

    private final ShipmentRepository shipmentRepository;
    private final CustomerRepository customerRepository;
    private final DeliveryAgentRepository deliveryAgentRepository;
    private final WarehouseRepository warehouseRepository;
    private final ShipmentAccessPolicy shipmentAccessPolicy;
    private final BusinessProfileSecurityService businessProfileSecurityService;
    
    // Shipment pricing constants

    private static final BigDecimal BASE_CHARGE =
            new BigDecimal("50.00");

    private static final BigDecimal WEIGHT_CHARGE_PER_KG =
            new BigDecimal("30.00");

    private static final BigDecimal FRAGILE_CHARGE =
            new BigDecimal("100.00");


    // Terminal shipment statuses

    private static final Set<ShipmentStatus> TERMINAL_STATUSES =
            Set.of(
                    ShipmentStatus.DELIVERED,
                    ShipmentStatus.CANCELLED,
                    ShipmentStatus.RETURNED
            );
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "trackingNo",
            "source",
            "destination",
            "weight",
            "deliveryDate",
            "status",
            "createdAt",
            "updatedAt",
            "pickedUpAt",
            "deliveredAt",
            "cancelledAt"
    );
    
	 // Validate customer
	
	    private void validateCustomer(Customer customer) {
	
	        if (!customer.isActive()) {
	
	            throw new ShipmentConflictException(
	                    "Inactive customer cannot create a shipment");
	        }
	    }
    
	 // Validate delivery agent

	    private void validateDeliveryAgent(DeliveryAgent deliveryAgent) {

	        // Check active status

	        if (!deliveryAgent.isActive()) {

	            throw new ShipmentConflictException(
	                    "Delivery agent is inactive");
	        }


	        // Check availability

	        if (!deliveryAgent.isAvailabilityStatus()) {

	            throw new ShipmentConflictException(
	                    "Delivery agent is not available");
	        }


	        // Check ongoing shipments

	        boolean hasOngoingShipment = shipmentRepository
	                .existsByDeliveryAgent_IdAndStatusNotIn(
	                        deliveryAgent.getId(),
	                        TERMINAL_STATUSES);

	        if (hasOngoingShipment) {

	            throw new ShipmentConflictException(
	                    "Delivery agent already has an ongoing shipment");
	        }
	    }
    
    // Validate warehouse
    private void validateWarehouse(
            Warehouse warehouse,
            Integer requiredPackages,
            BigDecimal requiredWeight) {

        // Check active status

        if (!Boolean.TRUE.equals(warehouse.getActive())) {

            throw new ShipmentConflictException(
                    "Warehouse is inactive");
        }


        // Check operational status

        if (warehouse.getOperationalStatus() != WarehouseStatus.OPEN) {

            throw new ShipmentConflictException(
                    "Warehouse is not operational");
        }


        // Calculate remaining package capacity

        int availablePackages = warehouse.getCapacity()
                - warehouse.getCurrentOccupancy();


        // Calculate remaining weight capacity

        BigDecimal availableWeight = warehouse.getCapacityWeight()
                .subtract(warehouse.getCurrentWeight());


        // Validate package capacity

        if (requiredPackages > availablePackages) {

            throw new ShipmentConflictException(
                    "Insufficient warehouse package capacity. "
                    + "Available capacity: " + availablePackages);
        }


        // Validate weight capacity

        if (requiredWeight.compareTo(availableWeight) > 0) {

            throw new ShipmentConflictException(
                    "Insufficient warehouse weight capacity. "
                    + "Available weight: " + availableWeight + " kg");
        }
    }
    
    // Generate unique tracking number
    private String generateTrackingNumber() {

        String date = LocalDate.now()
                .format(DateTimeFormatter.BASIC_ISO_DATE);

        for (int attempt = 0; attempt < 5; attempt++) {

            String uniquePart = UUID.randomUUID()
                    .toString()
                    .replace("-", "")
                    .substring(0, 12)
                    .toUpperCase(Locale.ROOT);

            String trackingNo =
                    "CLTS-" + date + "-" + uniquePart;

            if (!shipmentRepository.existsByTrackingNo(trackingNo)) {

                return trackingNo;
            }
        }

        throw new ShipmentConflictException(
                "Unable to generate a unique tracking number. Please retry");
    }
    
    // Create package
    private PackageEntity createPackage(PackageRequest request) {

        PackageEntity packageEntity = new PackageEntity();

        packageEntity.setPackageType(request.getPackageType());
        packageEntity.setPackageCount(request.getPackageCount());
        packageEntity.setFragile(request.getFragile());

        packageEntity.setLength(request.getLength());
        packageEntity.setWidth(request.getWidth());
        packageEntity.setHeight(request.getHeight());

        packageEntity.setDescription(request.getDescription());

        return packageEntity;
    }
    
    // Calculate shipment charges
    private BigDecimal calculateShipmentCharges(
            BigDecimal weight,
            Boolean fragile) {

        BigDecimal weightCharge =
                weight.multiply(WEIGHT_CHARGE_PER_KG);

        BigDecimal totalAmount =
                BASE_CHARGE.add(weightCharge);

        if (Boolean.TRUE.equals(fragile)) {

            totalAmount = totalAmount.add(FRAGILE_CHARGE);
        }

        totalAmount = totalAmount.setScale(
                2, RoundingMode.HALF_UP);


        // Validate maximum supported payment amount

        BigDecimal maximumAmount =
                new BigDecimal("9999999999.99");

        if (totalAmount.compareTo(maximumAmount) > 0) {

            throw new InvalidShipmentRequestException(
                    "Calculated shipment charges exceed the supported limit");
        }

        return totalAmount;
    }
    
    // Add tracking event
    private void addTrackingEvent(
            Shipment shipment,
            ShipmentStatus previousStatus,
            ShipmentStatus currentStatus,
            String location,
            String remarks) {

        TrackingHistory trackingHistory = new TrackingHistory();

        trackingHistory.setPreviousStatus(previousStatus);
        trackingHistory.setStatus(currentStatus);
        trackingHistory.setLocation(location);
        trackingHistory.setRemarks(remarks);

        shipment.addTrackingHistory(trackingHistory);
    }
    
    // ===== Entity-to-DTO conversion methods ====
    
    // Convert PackageEntity to PackageResponse
	    private PackageResponse convertToPackageResponse(
	            PackageEntity packageEntity) {
	
	        PackageResponse response = new PackageResponse();
	
	        response.setId(packageEntity.getId());
	        response.setShipmentId(packageEntity.getShipment().getId());
	        response.setPackageType(packageEntity.getPackageType());
	        response.setPackageCount(packageEntity.getPackageCount());
	        response.setFragile(packageEntity.getFragile());
	
	        response.setLength(packageEntity.getLength());
	        response.setWidth(packageEntity.getWidth());
	        response.setHeight(packageEntity.getHeight());
	
	        response.setDescription(packageEntity.getDescription());
	
	        return response;
	    }
    
	 // Convert Payment to PaymentResponse
	    private PaymentResponse convertToPaymentResponse(Payment payment) {

	        PaymentResponse response = new PaymentResponse();

	        response.setId(payment.getId());
	        response.setShipmentId(payment.getShipment().getId());

	        response.setAmount(payment.getAmount());
	        response.setPaymentMethod(payment.getPaymentMethod());
	        response.setPaymentStatus(payment.getPaymentStatus());

	        response.setTransactionReference(
	                payment.getTransactionReference());

	        response.setPaidAt(payment.getPaidAt());
	        response.setCreatedAt(payment.getCreatedAt());
	        response.setUpdatedAt(payment.getUpdatedAt());

	        return response;
	    }
	    
	 // Convert TrackingHistory to TrackingHistoryResponse
	    private TrackingHistoryResponse convertToTrackingHistoryResponse(
	            TrackingHistory history) {

	        TrackingHistoryResponse response =
	                new TrackingHistoryResponse();

	        response.setId(history.getId());
	        response.setShipmentId(history.getShipment().getId());

	        response.setTrackingNo(
	                history.getShipment().getTrackingNo());

	        response.setLocation(history.getLocation());
	        response.setRemarks(history.getRemarks());

	        response.setPreviousStatus(history.getPreviousStatus());
	        response.setStatus(history.getStatus());

	        response.setEventTimestamp(history.getEventTimestamp());

	        return response;
	    }
	 
	// Convert Shipment to ShipmentResponse
	    private ShipmentResponse convertToResponse(Shipment shipment) {

	        ShipmentResponse response = new ShipmentResponse();


	        // 1. Identification

	        response.setId(shipment.getId());
	        response.setTrackingNo(shipment.getTrackingNo());


	        // 2. Shipment information

	        response.setSource(shipment.getSource());
	        response.setDestination(shipment.getDestination());
	        response.setWeight(shipment.getWeight());


	        // 3. Sender information

	        response.setSenderName(shipment.getSenderName());
	        response.setSenderContact(shipment.getSenderContact());
	        response.setPickupAddress(shipment.getPickupAddress());
	        response.setPickupPincode(shipment.getPickupPincode());


	        // 4. Receiver information

	        response.setReceiverName(shipment.getReceiverName());
	        response.setReceiverContact(shipment.getReceiverContact());
	        response.setDeliveryAddress(shipment.getDeliveryAddress());
	        response.setDeliveryPincode(shipment.getDeliveryPincode());


	        // 5. Delivery information

	        response.setDeliveryDate(shipment.getDeliveryDate());
	        response.setStatus(shipment.getStatus());


	        // 6. Customer information

	        response.setCustomerId(shipment.getCustomer().getId());
	        response.setCustomerName(shipment.getCustomer().getName());


	        // 7. Delivery agent information

	        response.setDeliveryAgentId(
	                shipment.getDeliveryAgent().getId());

	        response.setDeliveryAgentName(
	                shipment.getDeliveryAgent().getName());


	        // 8. Warehouse information

	        response.setWarehouseId(
	                shipment.getWarehouse().getId());

	        response.setWarehouseName(
	                shipment.getWarehouse().getWarehouseName());

	        response.setWarehouseCode(
	                shipment.getWarehouse().getWarehouseCode());


	        // 9. Child entity information

	        response.setPackageEntity(
	                convertToPackageResponse(shipment.getPackageEntity()));

	        response.setPayment(
	                convertToPaymentResponse(shipment.getPayment()));

	        response.setTrackingHistory(
	                shipment.getTrackingHistory()
	                        .stream()
	                        .sorted(
	                            Comparator.comparing(
	                                TrackingHistory::getEventTimestamp)
	                                .thenComparing(TrackingHistory::getId))
	                        .map(this::convertToTrackingHistoryResponse)
	                        .toList());


	        // 10. Warehouse occupancy

	        response.setWarehouseOccupied(
	                shipment.getWarehouseOccupied());


	        // 11. Timestamps

	        response.setCreatedAt(shipment.getCreatedAt());
	        response.setUpdatedAt(shipment.getUpdatedAt());
	        response.setPickedUpAt(shipment.getPickedUpAt());
	        response.setDeliveredAt(shipment.getDeliveredAt());
	        response.setCancelledAt(shipment.getCancelledAt());


	        // 12. Additional information

	        response.setCancellationReason(
	                shipment.getCancellationReason());

	        response.setSpecialInstructions(
	                shipment.getSpecialInstructions());

	        return response;
	    }
	    
	// Generic response builder
	    private <T> ResponseEntity<ResponseStructure<T>> buildResponse(
	            HttpStatus status,
	            String message,
	            T data) {

	        ResponseStructure<T> response = new ResponseStructure<>();

	        response.setStatusCode(status.value());
	        response.setMessage(message);
	        response.setData(data);

	        return ResponseEntity.status(status).body(response);
	    }
	    
    // API 1 - Create Shipment

	    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            createShipment(ShipmentRequest request) {

        // 1. Validate delivery date

        if (request.getDeliveryDate().isBefore(LocalDate.now())) {

            throw new InvalidShipmentRequestException(
                    "Delivery date cannot be in the past");
        }


        // 2. Fetch and validate customer

        Customer customer = customerRepository
                .findByIdForUpdate(request.getCustomerId())
                .orElseThrow(() -> new IdNotFoundException(
                        "Customer not found with ID: "
                        + request.getCustomerId()));

        validateCustomer(customer);


        // 3. Fetch and validate delivery agent

        DeliveryAgent deliveryAgent = deliveryAgentRepository
                .findByIdForUpdate(request.getDeliveryAgentId())
                .orElseThrow(() -> new IdNotFoundException(
                        "Delivery agent not found with ID: "
                        + request.getDeliveryAgentId()));

        validateDeliveryAgent(deliveryAgent);


        // 4. Fetch and validate warehouse

        Warehouse warehouse = warehouseRepository
                .findByIdForUpdate(request.getWarehouseId())
                .orElseThrow(() -> new WarehouseNotFoundException(
                        "Warehouse not found with ID: "
                        + request.getWarehouseId()));

        validateWarehouse(
                warehouse,
                request.getPackageEntity().getPackageCount(),
                request.getWeight());


        // 5. Create shipment

        Shipment shipment = new Shipment();

        shipment.setTrackingNo(generateTrackingNumber());

        shipment.setSource(request.getSource().trim());
        shipment.setDestination(request.getDestination().trim());
        shipment.setWeight(request.getWeight());

        shipment.setSenderName(request.getSenderName().trim());
        shipment.setSenderContact(request.getSenderContact());
        shipment.setPickupAddress(request.getPickupAddress().trim());
        shipment.setPickupPincode(request.getPickupPincode());

        shipment.setReceiverName(request.getReceiverName().trim());
        shipment.setReceiverContact(request.getReceiverContact());
        shipment.setDeliveryAddress(request.getDeliveryAddress().trim());
        shipment.setDeliveryPincode(request.getDeliveryPincode());

        shipment.setDeliveryDate(request.getDeliveryDate());
        shipment.setSpecialInstructions(
                request.getSpecialInstructions());

        shipment.setStatus(ShipmentStatus.ORDER_PLACED);
        shipment.setWarehouseOccupied(false);


        // 6. Associate existing entities

        shipment.setCustomer(customer);
        shipment.setDeliveryAgent(deliveryAgent);
        shipment.setWarehouse(warehouse);


        // 7. Create and attach package

        PackageEntity packageEntity =
                createPackage(request.getPackageEntity());

        shipment.attachPackage(packageEntity);


        // 8. Calculate charges and attach payment

        Payment payment = new Payment();

        payment.setAmount(calculateShipmentCharges(
                request.getWeight(),
                packageEntity.getFragile()));

        payment.setPaymentMethod(request.getPaymentMethod());
        payment.setPaymentStatus(PaymentStatus.PENDING);

        shipment.attachPayment(payment);


        // 9. Generate initial tracking history

        addTrackingEvent(
                shipment,
                null,
                ShipmentStatus.ORDER_PLACED,
                shipment.getSource(),
                "Shipment created successfully");


        // 10. Mark delivery agent unavailable

        deliveryAgent.setAvailabilityStatus(false);


        // 11. Save shipment and associated child entities

        Shipment savedShipment =
                shipmentRepository.saveAndFlush(shipment);


        // 12. Convert entity into response DTO

        ShipmentResponse response =
                convertToResponse(savedShipment);


        // 13. Return response

        return buildResponse(
                HttpStatus.CREATED,
                "Shipment created successfully",
                response);
    }
    
	 // API 2 - Get All Shipments
	
	    @Transactional(readOnly = true)
	    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
	            getAllShipments() {
	
	        List<Shipment> shipments = shipmentRepository.findAll(
	                Sort.by(Sort.Direction.ASC, "id"));
	
	        List<ShipmentResponse> responses = shipments.stream()
	                .map(this::convertToResponse)
	                .toList();
	
	        return buildResponse(
	                HttpStatus.OK,
	                "Shipments fetched successfully",
	                responses);
	    }
	    
	 // API 3 - Get Shipment By ID
	
	    @Transactional(readOnly = true)
	    public ResponseEntity<ResponseStructure<ShipmentResponse>>
	            getShipmentById(Long id) {
	
	        if (id == null || id <= 0) {
	
	            throw new InvalidShipmentRequestException(
	                    "Shipment ID must be greater than zero");
	        }
	
	        Shipment shipment = shipmentRepository.findById(id)
	                .orElseThrow(() -> new ShipmentNotFoundException(
	                        "Shipment not found with ID: " + id));
	
	        return buildResponse(
	                HttpStatus.OK,
	                "Shipment fetched successfully",
	                convertToResponse(shipment));
	    }
	    
	 // API 4 - Get Shipment By Tracking Number
	
	    @Transactional(readOnly = true)
	    public ResponseEntity<ResponseStructure<ShipmentResponse>>
	            getShipmentByTrackingNo(String trackingNo) {
	
	        if (trackingNo == null || trackingNo.isBlank()) {
	
	            throw new InvalidShipmentRequestException(
	                    "Tracking number must not be empty");
	        }
	
	        String normalizedTrackingNo = trackingNo.trim()
	                .toUpperCase(Locale.ROOT);
	
	        Shipment shipment = shipmentRepository
	                .findByTrackingNo(normalizedTrackingNo)
	                .orElseThrow(() -> new ShipmentNotFoundException(
	                        "Shipment not found with tracking number: "
	                                + normalizedTrackingNo));
	
	        return buildResponse(
	                HttpStatus.OK,
	                "Shipment fetched successfully",
	                convertToResponse(shipment));
	    }
    
	   // API 5 — Get Shipments By Customer ID
	    @Transactional(readOnly = true)
	    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
	            getShipmentsByCustomerId(Long customerId) {

	        if (customerId == null || customerId <= 0) {
	            throw new InvalidShipmentRequestException(
	                    "Customer ID must be greater than zero");
	        }

	        if (!customerRepository.existsById(customerId)) {
	            throw new IdNotFoundException(
	                    "Customer not found with ID: " + customerId);
	        }

	        List<Shipment> shipments = shipmentRepository
	                .findByCustomer_IdOrderByIdAsc(customerId);

	        List<ShipmentResponse> responses = shipments.stream()
	                .map(this::convertToResponse)
	                .toList();

	        return buildResponse(
	                HttpStatus.OK,
	                "Customer shipments fetched successfully",
	                responses);
	    }
	    
	   // API 6 — Get Shipments By Warehouse ID
		    @Transactional(readOnly = true)
		    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
		            getShipmentsByWarehouseId(Long warehouseId) {
	
		        if (warehouseId == null || warehouseId <= 0) {
		            throw new InvalidShipmentRequestException(
		                    "Warehouse ID must be greater than zero");
		        }
	
		        if (!warehouseRepository.existsById(warehouseId)) {
		            throw new WarehouseNotFoundException(
		                    "Warehouse not found with ID: " + warehouseId);
		        }
	
		        List<Shipment> shipments = shipmentRepository
		                .findByWarehouse_IdOrderByIdAsc(warehouseId);
	
		        List<ShipmentResponse> responses = shipments.stream()
		                .map(this::convertToResponse)
		                .toList();
	
		        return buildResponse(
		                HttpStatus.OK,
		                "Warehouse shipments fetched successfully",
		                responses);
		    }
		 
		  // API 7 — Get Shipments By Delivery Agent ID
		    @Transactional(readOnly = true)
		    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
		            getShipmentsByDeliveryAgentId(Long agentId) {

		        if (agentId == null || agentId <= 0) {
		            throw new InvalidShipmentRequestException(
		                    "Delivery agent ID must be greater than zero");
		        }

		        if (!deliveryAgentRepository.existsById(agentId)) {
		            throw new IdNotFoundException(
		                    "Delivery agent not found with ID: " + agentId);
		        }

		        List<Shipment> shipments = shipmentRepository
		                .findByDeliveryAgent_IdOrderByIdAsc(agentId);

		        List<ShipmentResponse> responses = shipments.stream()
		                .map(this::convertToResponse)
		                .toList();

		        return buildResponse(
		                HttpStatus.OK,
		                "Delivery agent shipments fetched successfully",
		                responses);
		    }
		    
		// API 8 — Get Shipments By Route
		    @Transactional(readOnly = true)
		    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
		            getShipmentsByRoute(String source, String destination) {

		        if (source == null || source.isBlank()) {
		            throw new InvalidShipmentRequestException(
		                    "Source must not be empty");
		        }

		        if (destination == null || destination.isBlank()) {
		            throw new InvalidShipmentRequestException(
		                    "Destination must not be empty");
		        }

		        String normalizedSource = source.trim();
		        String normalizedDestination = destination.trim();

		        if (normalizedSource.length() > 100 ||
		                normalizedDestination.length() > 100) {

		            throw new InvalidShipmentRequestException(
		                    "Source and destination must not exceed 100 characters");
		        }

		        List<Shipment> shipments = shipmentRepository
		                .findBySourceIgnoreCaseAndDestinationIgnoreCaseOrderByIdAsc(
		                        normalizedSource, normalizedDestination);

		        List<ShipmentResponse> responses = shipments.stream()
		                .map(this::convertToResponse)
		                .toList();

		        return buildResponse(
		                HttpStatus.OK,
		                "Shipments fetched by route successfully",
		                responses);
		    }
		    
		    
		 // API 9 — Get Shipments By Delivery Date
		    @Transactional(readOnly = true)
		    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
		            getShipmentsByDeliveryDate(LocalDate deliveryDate) {

		        if (deliveryDate == null) {
		            throw new InvalidShipmentRequestException(
		                    "Delivery date must not be empty");
		        }

		        List<Shipment> shipments = shipmentRepository
		                .findByDeliveryDateOrderByIdAsc(deliveryDate);

		        List<ShipmentResponse> responses = shipments.stream()
		                .map(this::convertToResponse)
		                .toList();

		        return buildResponse(
		                HttpStatus.OK,
		                "Shipments fetched by delivery date successfully",
		                responses);
		    }
		    
		 // API 10 — Get Shipments By Status
		    @Transactional(readOnly = true)
		    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
		            getShipmentsByStatus(String status) {

		        if (status == null || status.isBlank()) {
		            throw new InvalidShipmentStatusException(
		                    "Shipment status must not be empty");
		        }

		        ShipmentStatus shipmentStatus;

		        try {
		            shipmentStatus = ShipmentStatus.valueOf(
		                    status.trim().toUpperCase(Locale.ROOT));

		        } catch (IllegalArgumentException e) {

		            throw new InvalidShipmentStatusException(
		                    "Invalid shipment status: " + status);
		        }

		        List<Shipment> shipments = shipmentRepository
		                .findByStatusOrderByIdAsc(shipmentStatus);

		        List<ShipmentResponse> responses = shipments.stream()
		                .map(this::convertToResponse)
		                .toList();

		        return buildResponse(
		                HttpStatus.OK,
		                "Shipments fetched by status successfully",
		                responses);
		    }
		    
		 // API 11 - Shipment Pagination and Sorting
		    @Transactional(readOnly = true)
		    public ResponseEntity<ResponseStructure<Page<ShipmentResponse>>>
		            getShipmentsWithPaginationAndSorting(
		                    int page, int size,
		                    String sortBy, String sortDirection) {

		        // 1. Validate page number
		        if (page < 0) {
		            throw new InvalidShipmentRequestException(
		                    "Page number must be zero or greater");
		        }

		        // 2. Validate page size
		        if (size < 1 || size > 100) {
		            throw new InvalidShipmentRequestException(
		                    "Page size must be between 1 and 100");
		        }

		        // 3. Validate sorting field
		        if (sortBy == null || sortBy.isBlank()) {
		            throw new InvalidShipmentRequestException(
		                    "Sorting field must not be empty");
		        }

		        String normalizedSortBy = sortBy.trim();

		        if (!ALLOWED_SORT_FIELDS.contains(normalizedSortBy)) {
		            throw new InvalidShipmentRequestException(
		                    "Invalid sorting field: " + normalizedSortBy);
		        }

		        // 4. Validate sorting direction
		        if (sortDirection == null || sortDirection.isBlank()) {
		            throw new InvalidShipmentRequestException(
		                    "Sort direction must not be empty");
		        }

		        String normalizedDirection = sortDirection.trim()
		                .toUpperCase(Locale.ROOT);

		        if (!normalizedDirection.equals("ASC")
		                && !normalizedDirection.equals("DESC")) {

		            throw new InvalidShipmentRequestException(
		                    "Sort direction must be ASC or DESC");
		        }

		        // 5. Create sorting configuration
		        Sort.Direction direction =
		                Sort.Direction.fromString(normalizedDirection);

		        Sort sort = Sort.by(direction, normalizedSortBy);

		        // 6. Add secondary sorting for stable results
		        if (!normalizedSortBy.equals("id")) {
		            sort = sort.and(Sort.by(Sort.Direction.ASC, "id"));
		        }

		        // 7. Create pagination configuration
		        Pageable pageable = PageRequest.of(page, size, sort);

		        // 8. Fetch paginated shipments
		        Page<Shipment> shipmentPage =
		                shipmentRepository.findAll(pageable);

		        // 9. Convert entities into response DTOs
		        Page<ShipmentResponse> responsePage =
		                shipmentPage.map(this::convertToResponse);

		        // 10. Return response
		        return buildResponse(
		                HttpStatus.OK,
		                "Shipments fetched successfully with pagination and sorting",
		                responsePage);
		    }  
		
// ========== Update Shipment Status =============
		    
		 // Allowed shipment lifecycle transitions
		    private static final Map<ShipmentStatus, Set<ShipmentStatus>>
		            ALLOWED_STATUS_TRANSITIONS = Map.of(

		            ShipmentStatus.ORDER_PLACED,
		            Set.of(ShipmentStatus.PICKUP_SCHEDULED),

		            ShipmentStatus.PICKUP_SCHEDULED,
		            Set.of(ShipmentStatus.PICKED_UP),

		            ShipmentStatus.PICKED_UP,
		            Set.of(ShipmentStatus.IN_WAREHOUSE),

		            ShipmentStatus.IN_WAREHOUSE,
		            Set.of(ShipmentStatus.IN_TRANSIT),

		            ShipmentStatus.IN_TRANSIT,
		            Set.of(ShipmentStatus.OUT_FOR_DELIVERY),

		            ShipmentStatus.OUT_FOR_DELIVERY,
		            Set.of(
		                    ShipmentStatus.DELIVERED,
		                    ShipmentStatus.DELIVERY_FAILED
		            ),

		            ShipmentStatus.DELIVERY_FAILED,
		            Set.of(
		                    ShipmentStatus.OUT_FOR_DELIVERY,
		                    ShipmentStatus.RETURN_IN_TRANSIT
		            ),

		            ShipmentStatus.RETURN_IN_TRANSIT,
		            Set.of(ShipmentStatus.RETURNED)
		    );   
		    
    // Normalize shipment status
		    
		    private ShipmentStatus parseShipmentStatus(String status) {

		        if (status == null || status.isBlank()) {
		            throw new InvalidShipmentStatusException(
		                    "Shipment status must not be empty");
		        }

		        try {
		            return ShipmentStatus.valueOf(
		                    status.trim().toUpperCase(Locale.ROOT));

		        } catch (IllegalArgumentException e) {

		            throw new InvalidShipmentStatusException(
		                    "Invalid shipment status: " + status);
		        }
		    } 
    // Validate status transition 
		    private void validateStatusTransition(
		            ShipmentStatus currentStatus,
		            ShipmentStatus newStatus) {

		        // Prevent modifications to terminal shipments
		        if (TERMINAL_STATUSES.contains(currentStatus)) {

		            throw new InvalidShipmentStatusTransitionException(
		                    "Cannot update shipment with terminal status: "
		                            + currentStatus);
		        }

		        // Prevent duplicate status updates
		        if (currentStatus == newStatus) {

		            throw new InvalidShipmentStatusTransitionException(
		                    "Shipment already has status: " + currentStatus);
		        }

		        // Cancellation requires dedicated business logic
		        if (newStatus == ShipmentStatus.CANCELLED) {

		            throw new InvalidShipmentStatusTransitionException(
		                    "Use the dedicated shipment cancellation API");
		        }

		        // Check allowed lifecycle transitions
		        Set<ShipmentStatus> allowedStatuses =
		                ALLOWED_STATUS_TRANSITIONS.getOrDefault(
		                        currentStatus, Set.of());

		        if (!allowedStatuses.contains(newStatus)) {

		            throw new InvalidShipmentStatusTransitionException(
		                    "Invalid shipment status transition from "
		                            + currentStatus + " to " + newStatus);
		        }
		    }

     // Prepare tracking remarks
		    private String prepareTrackingRemarks(
		            ShipmentStatus newStatus, String remarks) {

		        String normalizedRemarks =
		                remarks == null ? "" : remarks.trim();

		        if (normalizedRemarks.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Remarks must not exceed 500 characters");
		        }

		        // Reason is mandatory for failed delivery and return
		        if ((newStatus == ShipmentStatus.DELIVERY_FAILED
		                || newStatus == ShipmentStatus.RETURN_IN_TRANSIT)
		                && normalizedRemarks.isBlank()) {

		            throw new InvalidShipmentRequestException(
		                    "Remarks are required for status: " + newStatus);
		        }

		        if (!normalizedRemarks.isBlank()) {
		            return normalizedRemarks;
		        }

		        // Generate default tracking remarks
		        return switch (newStatus) {

		            case PICKUP_SCHEDULED ->
		                    "Shipment pickup scheduled successfully";

		            case PICKED_UP ->
		                    "Shipment picked up from sender";

		            case IN_WAREHOUSE ->
		                    "Shipment received at warehouse";

		            case IN_TRANSIT ->
		                    "Shipment dispatched from warehouse";

		            case OUT_FOR_DELIVERY ->
		                    "Shipment out for delivery";

		            case DELIVERED ->
		                    "Shipment delivered successfully";

		            case RETURNED ->
		                    "Shipment returned to sender successfully";

		            default ->
		                    "Shipment status updated to " + newStatus;
		        };
		    }
	
    // Validate warehouse occupancy state
		    private void validateShipmentOccupancyState(Shipment shipment) {

		        Boolean occupied = shipment.getWarehouseOccupied();

		        if (occupied == null) {

		            throw new ShipmentConflictException(
		                    "Shipment warehouse occupancy state is invalid");
		        }

		        boolean expectedOccupancy =
		                shipment.getStatus() == ShipmentStatus.IN_WAREHOUSE;

		        if (occupied.booleanValue() != expectedOccupancy) {

		            throw new ShipmentConflictException(
		                    "Shipment status and warehouse occupancy are inconsistent");
		        }
		    }  
	
    // Validate warehouse inventory

		    private void validateWarehouseInventory(Warehouse warehouse) {

		        if (warehouse.getCurrentOccupancy() == null
		                || warehouse.getCurrentWeight() == null
		                || warehouse.getCapacity() == null
		                || warehouse.getCapacityWeight() == null) {

		            throw new ShipmentConflictException(
		                    "Warehouse inventory data is incomplete");
		        }

		        if (warehouse.getCurrentOccupancy() < 0
		                || warehouse.getCurrentWeight().signum() < 0
		                || warehouse.getCapacity() <= 0
		                || warehouse.getCapacityWeight().signum() <= 0) {

		            throw new ShipmentConflictException(
		                    "Warehouse inventory data is invalid");
		        }

		        if (warehouse.getCurrentOccupancy() > warehouse.getCapacity()
		                || warehouse.getCurrentWeight().compareTo(
		                        warehouse.getCapacityWeight()) > 0) {

		            throw new ShipmentConflictException(
		                    "Warehouse occupancy exceeds configured capacity");
		        }
		    }
		    
	// Receive shipment at warehouse  PICKED_UP → IN_WAREHOUSE
		    private void receiveShipmentAtWarehouse(Shipment shipment) {

		        // Prevent duplicate occupancy
		        if (Boolean.TRUE.equals(shipment.getWarehouseOccupied())) {

		            throw new ShipmentConflictException(
		                    "Shipment already occupies warehouse capacity");
		        }

		        // Validate package and shipment weight
		        PackageEntity packageEntity = shipment.getPackageEntity();

		        if (packageEntity == null
		                || packageEntity.getPackageCount() == null
		                || packageEntity.getPackageCount() <= 0
		                || shipment.getWeight() == null
		                || shipment.getWeight().signum() <= 0) {

		            throw new ShipmentConflictException(
		                    "Shipment package or weight information is invalid");
		        }

		        // Lock assigned warehouse
		        Warehouse warehouse = warehouseRepository
		                .findByIdForUpdate(shipment.getWarehouse().getId())
		                .orElseThrow(() -> new ShipmentConflictException(
		                        "Assigned warehouse not found"));

		        // Validate warehouse inventory
		        validateWarehouseInventory(warehouse);

		        // Validate active warehouse
		        if (!Boolean.TRUE.equals(warehouse.getActive())) {

		            throw new ShipmentConflictException(
		                    "Assigned warehouse is inactive");
		        }

		        // Validate operational status
		        if (warehouse.getOperationalStatus() != WarehouseStatus.OPEN) {

		            throw new ShipmentConflictException(
		                    "Assigned warehouse is not open");
		        }

		        int requiredPackages = packageEntity.getPackageCount();

		        BigDecimal requiredWeight = shipment.getWeight();

		        // Calculate remaining capacity
		        int remainingPackages =
		                warehouse.getCapacity()
		                        - warehouse.getCurrentOccupancy();

		        BigDecimal remainingWeight =
		                warehouse.getCapacityWeight()
		                        .subtract(warehouse.getCurrentWeight());

		        // Validate package capacity
		        if (requiredPackages > remainingPackages) {

		            throw new ShipmentConflictException(
		                    "Insufficient warehouse package capacity");
		        }

		        // Validate weight capacity
		        if (requiredWeight.compareTo(remainingWeight) > 0) {

		            throw new ShipmentConflictException(
		                    "Insufficient warehouse weight capacity");
		        }

		        // Increase actual warehouse occupancy
		        warehouse.setCurrentOccupancy(
		                warehouse.getCurrentOccupancy() + requiredPackages);

		        warehouse.setCurrentWeight(
		                warehouse.getCurrentWeight().add(requiredWeight));

		        // Mark shipment as physically stored
		        shipment.setWarehouseOccupied(true);
		    }
		    
   // Dispatch shipment from warehouse  IN_WAREHOUSE → IN_TRANSIT
		    private void dispatchShipmentFromWarehouse(Shipment shipment) {

		        // Shipment must physically occupy warehouse space
		        if (!Boolean.TRUE.equals(shipment.getWarehouseOccupied())) {

		            throw new ShipmentConflictException(
		                    "Shipment does not occupy warehouse capacity");
		        }

		        PackageEntity packageEntity = shipment.getPackageEntity();

		        if (packageEntity == null
		                || packageEntity.getPackageCount() == null
		                || packageEntity.getPackageCount() <= 0
		                || shipment.getWeight() == null
		                || shipment.getWeight().signum() <= 0) {

		            throw new ShipmentConflictException(
		                    "Shipment package or weight information is invalid");
		        }

		        // Lock assigned warehouse
		        Warehouse warehouse = warehouseRepository
		                .findByIdForUpdate(shipment.getWarehouse().getId())
		                .orElseThrow(() -> new ShipmentConflictException(
		                        "Assigned warehouse not found"));

		        validateWarehouseInventory(warehouse);

		        int packageCount = packageEntity.getPackageCount();

		        BigDecimal shipmentWeight = shipment.getWeight();

		        // Prevent negative package occupancy
		        if (warehouse.getCurrentOccupancy() < packageCount) {

		            throw new ShipmentConflictException(
		                    "Warehouse package occupancy is inconsistent");
		        }

		        // Prevent negative weight occupancy
		        if (warehouse.getCurrentWeight().compareTo(shipmentWeight) < 0) {

		            throw new ShipmentConflictException(
		                    "Warehouse weight occupancy is inconsistent");
		        }

		        // Release warehouse capacity
		        warehouse.setCurrentOccupancy(
		                warehouse.getCurrentOccupancy() - packageCount);

		        warehouse.setCurrentWeight(
		                warehouse.getCurrentWeight().subtract(shipmentWeight));

		        // Shipment is no longer physically stored
		        shipment.setWarehouseOccupied(false);
		    }
		    
	// Validate assigned delivery agent
		    private DeliveryAgent lockAssignedDeliveryAgent(Shipment shipment) {

		        if (shipment.getDeliveryAgent() == null) {

		            throw new ShipmentConflictException(
		                    "Shipment does not have an assigned delivery agent");
		        }

		        return deliveryAgentRepository
		                .findByIdForUpdate(shipment.getDeliveryAgent().getId())
		                .orElseThrow(() -> new ShipmentConflictException(
		                        "Assigned delivery agent not found"));
		    }
		    
	// Release delivery agent
		    private void releaseDeliveryAgent(DeliveryAgent deliveryAgent) {

		        boolean hasOngoingShipment = shipmentRepository
		                .existsByDeliveryAgent_IdAndStatusNotIn(
		                        deliveryAgent.getId(),
		                        TERMINAL_STATUSES);

		        deliveryAgent.setAvailabilityStatus(
		                deliveryAgent.isActive() && !hasOngoingShipment);
		    }
	
	// Validate and settle delivery payment
		    private void processDeliveryPayment(
		            Shipment shipment, LocalDateTime currentTime) {

		        Payment payment = shipment.getPayment();

		        if (payment == null
		                || payment.getPaymentMethod() == null
		                || payment.getPaymentStatus() == null) {

		            throw new ShipmentConflictException(
		                    "Shipment payment information is invalid");
		        }

		        // Payment already successful
		        if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {
		            return;
		        }

		        // Cash on delivery settlement
		        if (payment.getPaymentMethod() == PaymentMethod.CASH
		                && payment.getPaymentStatus() == PaymentStatus.PENDING) {

		            payment.setPaymentStatus(PaymentStatus.SUCCESS);

		            payment.setPaidAt(currentTime);

		            return;
		        }

		        // Reject unpaid or invalid payment states
		        throw new ShipmentConflictException(
		                "Shipment cannot be delivered until payment is successful");
		    }  
		 
	// Process cancellation or return payment
		    private void processCancellationOrReturnPayment(Shipment shipment) {

		        Payment payment = shipment.getPayment();

		        if (payment == null || payment.getPaymentStatus() == null) {

		            throw new ShipmentConflictException(
		                    "Shipment payment information is invalid");
		        }

		        switch (payment.getPaymentStatus()) {

		            case PENDING, FAILED ->
		                    payment.setPaymentStatus(PaymentStatus.CANCELLED);

		            case SUCCESS ->
		                    payment.setPaymentStatus(PaymentStatus.REFUNDED);

		            case REFUNDED, CANCELLED -> {
		                // Preserve existing terminal payment status
		            }
		        }
		    }   
		
		 // API 12 - Update Shipment Status
		    @Transactional(isolation = Isolation.READ_COMMITTED)
		    public ResponseEntity<ResponseStructure<ShipmentResponse>>
		            updateShipmentStatus(
		                    Long id, ShipmentStatusUpdateRequest request) {

		        return executeShipmentStatusUpdate(id, request, null);
		    }


    // Authorized shipment status update
		 @Transactional(isolation = Isolation.READ_COMMITTED)
		 public ResponseEntity<ResponseStructure<ShipmentResponse>>
		         updateAuthorizedShipmentStatus(
		                 Long id,
		                 ShipmentStatusUpdateRequest request,
		                 AccountPrincipal principal) {

		     UserRole role =
		             shipmentAccessPolicy.requireBusinessRole(principal);

		     // Staff retain existing permissions

		     if (shipmentAccessPolicy.isStaff(principal)) {

		         return updateShipmentStatus(id, request);
		     }

		     // Only delivery agents may update assigned shipments

		     if (role != UserRole.DELIVERY_AGENT) {

		         throw new AccessDeniedException("Access denied");
		     }

		     businessProfileSecurityService.lockAccountManagement();

		     return executeShipmentStatusUpdate(
		             id, request, principal);
		 }

    // Shared shipment status business logic
    private ResponseEntity<ResponseStructure<ShipmentResponse>>
            executeShipmentStatusUpdate(
                    Long id,
                    ShipmentStatusUpdateRequest request,
                    AccountPrincipal principal) {

		        // 1. Validate shipment ID
		        if (id == null || id <= 0) {

		            throw new InvalidShipmentRequestException(
		                    "Shipment ID must be greater than zero");
		        }

		        // 2. Validate request
		        if (request == null) {

		            throw new InvalidShipmentRequestException(
		                    "Shipment status update request is required");
		        }

		        // 3. Normalize requested status
		        ShipmentStatus newStatus =
		                parseShipmentStatus(request.getStatus());

		        // 4. Validate tracking location
		        if (request.getLocation() == null
		                || request.getLocation().isBlank()) {

		            throw new InvalidShipmentRequestException(
		                    "Tracking location is required");
		        }

		        String location = request.getLocation().trim();

		        if (location.length() > 150) {

		            throw new InvalidShipmentRequestException(
		                    "Tracking location must not exceed 150 characters");
		        }

		        // 5. Prepare tracking remarks
		        String remarks = prepareTrackingRemarks(
		                newStatus, request.getRemarks());

		        // 6. Find and lock shipment
		        Shipment shipment = shipmentRepository
		                .findByIdForUpdate(id)
		                .orElseThrow(() -> new ShipmentNotFoundException(
		                        principal == null
                                ? "Shipment not found with ID: " + id
                                : "Shipment not found"));

        // Verify current assignment and account under the transaction locks.
        if (principal != null) {
            shipmentAccessPolicy.requireShipmentAccess(shipment, principal);
            businessProfileSecurityService.validateLockedSelfAccount(principal);
        }

		        // 7. Get current shipment status
		        ShipmentStatus currentStatus = shipment.getStatus();

		        // 8. Validate lifecycle transition
		        validateStatusTransition(currentStatus, newStatus);

        if (principal != null) {
            validateDeliveryAgentStatusPermission(newStatus);
        }

		        // 9. Validate existing warehouse occupancy state
		        validateShipmentOccupancyState(shipment);

		        // 10. Lock assigned delivery agent
		        DeliveryAgent deliveryAgent =
		                lockAssignedDeliveryAgent(shipment);

		        // 11. Validate agent state
		        if (!deliveryAgent.isActive()
		                && !TERMINAL_STATUSES.contains(newStatus)) {

		            throw new ShipmentConflictException(
		                    "Assigned delivery agent is inactive");
		        }

		        // Ensure ongoing shipment keeps agent unavailable
		        deliveryAgent.setAvailabilityStatus(false);

		        // 12. Generate lifecycle timestamp
		        LocalDateTime currentTime = LocalDateTime.now();

		        // 13. Execute status-specific business logic
		        switch (newStatus) {

		            case PICKUP_SCHEDULED -> {
		                // No additional database operation required
		            }

		            case PICKED_UP -> {

		                if (shipment.getPickedUpAt() != null) {

		                    throw new ShipmentConflictException(
		                            "Shipment pickup timestamp already exists");
		                }

		                shipment.setPickedUpAt(currentTime);
		            }

		            case IN_WAREHOUSE ->
		                    receiveShipmentAtWarehouse(shipment);

		            case IN_TRANSIT ->
		                    dispatchShipmentFromWarehouse(shipment);

		            case OUT_FOR_DELIVERY -> {
		                // Agent remains assigned and unavailable
		            }

		            case DELIVERED -> {

		                if (shipment.getDeliveredAt() != null) {

		                    throw new ShipmentConflictException(
		                            "Shipment delivery timestamp already exists");
		                }

		                processDeliveryPayment(shipment, currentTime);

		                shipment.setDeliveredAt(currentTime);
		            }

		            case DELIVERY_FAILED -> {
		                // Preserve payment and agent assignment
		            }

		            case RETURN_IN_TRANSIT -> {
		                // Preserve payment and agent assignment
		            }

		            case RETURNED ->
		                    processCancellationOrReturnPayment(shipment);

		            default ->
		                    throw new InvalidShipmentStatusTransitionException(
		                            "Unsupported shipment status update: "
		                                    + newStatus);
		        }

		        // 14. Update shipment status
		        shipment.setStatus(newStatus);

		        // 15. Create tracking history record
		        addTrackingEvent(
		                shipment,
		                currentStatus,
		                newStatus,
		                location,
		                remarks);

		        // 16. Persist and flush changes
		        Shipment updatedShipment =
		                shipmentRepository.saveAndFlush(shipment);

		        // 17. Release agent for terminal shipments
		        if (TERMINAL_STATUSES.contains(newStatus)) {

		            releaseDeliveryAgent(deliveryAgent);

		            // Flush updated agent availability
		            shipmentRepository.flush();
		        }

		        // 18. Convert entity into response DTO
		        ShipmentResponse response =
                principal == null
                        ? convertToResponse(updatedShipment)
                        : convertToAuthorizedResponse(updatedShipment, principal);

		        // 19. Return response
		        return buildResponse(
		                HttpStatus.OK,
		                "Shipment status updated successfully",
		                response);
		    }

    // Delivery agents may perform only assigned pickup and delivery operations.
    private void validateDeliveryAgentStatusPermission(
            ShipmentStatus newStatus) {

        Set<ShipmentStatus> allowedStatuses = Set.of(
                ShipmentStatus.PICKED_UP,
                ShipmentStatus.OUT_FOR_DELIVERY,
                ShipmentStatus.DELIVERED,
                ShipmentStatus.DELIVERY_FAILED
        );

        if (!allowedStatuses.contains(newStatus)) {
            throw new AccessDeniedException(
                    "Shipment status update is not permitted");
        }
    }


		    private void validateNonTerminalShipment(Shipment shipment) {

		        if (TERMINAL_STATUSES.contains(shipment.getStatus())) {

		            throw new ShipmentConflictException(
		                    "Cannot modify shipment with terminal status: "
		                            + shipment.getStatus());
		        }
		    }
		    
	
		 // API 13 - Reassign Delivery Agent
		    @Transactional(isolation = Isolation.READ_COMMITTED)
		    public ResponseEntity<ResponseStructure<ShipmentResponse>>
		            reassignDeliveryAgent(
		                    Long id, ShipmentAgentUpdateRequest request) {

		        // 1. Validate shipment ID
		        if (id == null || id <= 0) {

		            throw new InvalidShipmentRequestException(
		                    "Shipment ID must be greater than zero");
		        }

		        // 2. Validate request
		        if (request == null) {

		            throw new InvalidShipmentRequestException(
		                    "Delivery agent reassignment request is required");
		        }

		        Long newAgentId = request.getDeliveryAgentId();

		        if (newAgentId == null || newAgentId <= 0) {

		            throw new InvalidShipmentRequestException(
		                    "Delivery agent ID must be greater than zero");
		        }

		        // 3. Validate tracking location
		        if (request.getLocation() == null
		                || request.getLocation().isBlank()) {

		            throw new InvalidShipmentRequestException(
		                    "Tracking location is required");
		        }

		        String location = request.getLocation().trim();

		        if (location.length() > 150) {

		            throw new InvalidShipmentRequestException(
		                    "Tracking location must not exceed 150 characters");
		        }

		        // 4. Validate reassignment remarks
		        if (request.getRemarks() == null
		                || request.getRemarks().isBlank()) {

		            throw new InvalidShipmentRequestException(
		                    "Reassignment remarks are required");
		        }

		        String remarks = request.getRemarks().trim();

		        // 5. Find and lock shipment
		        Shipment shipment = shipmentRepository
		                .findByIdForUpdate(id)
		                .orElseThrow(() -> new ShipmentNotFoundException(
		                        "Shipment not found with ID: " + id));

		        // 6. Prevent terminal shipment modification
		        validateNonTerminalShipment(shipment);

		        // 7. Validate warehouse occupancy consistency
		        validateShipmentOccupancyState(shipment);

		        // 8. Validate existing delivery agent
		        if (shipment.getDeliveryAgent() == null) {

		            throw new ShipmentConflictException(
		                    "Shipment does not have an assigned delivery agent");
		        }

		        Long oldAgentId = shipment.getDeliveryAgent().getId();

		        // 9. Prevent reassignment to the same agent
		        if (oldAgentId.equals(newAgentId)) {

		            throw new ShipmentConflictException(
		                    "Shipment is already assigned to delivery agent ID: "
		                            + newAgentId);
		        }

		        // 10. Determine consistent locking order
		        Long firstAgentId = Math.min(oldAgentId, newAgentId);

		        Long secondAgentId = Math.max(oldAgentId, newAgentId);

		        // 11. Lock both delivery agents in ascending ID order
		        DeliveryAgent firstAgent = deliveryAgentRepository
		                .findByIdForUpdate(firstAgentId)
		                .orElseThrow(() -> new IdNotFoundException(
		                        "Delivery agent not found with ID: "
		                                + firstAgentId));

		        DeliveryAgent secondAgent = deliveryAgentRepository
		                .findByIdForUpdate(secondAgentId)
		                .orElseThrow(() -> new IdNotFoundException(
		                        "Delivery agent not found with ID: "
		                                + secondAgentId));

		        // 12. Identify previous and new delivery agents
		        DeliveryAgent oldAgent =
		                firstAgent.getId().equals(oldAgentId)
		                        ? firstAgent : secondAgent;

		        DeliveryAgent newAgent =
		                firstAgent.getId().equals(newAgentId)
		                        ? firstAgent : secondAgent;

		        // 13. Validate new delivery agent
		        validateDeliveryAgent(newAgent);

		        // 14. Prepare tracking history remarks
		        String trackingRemarks =
		                "Delivery agent reassigned from "
		                        + oldAgent.getName()
		                        + " (ID: " + oldAgentId + ") to "
		                        + newAgent.getName()
		                        + " (ID: " + newAgentId + "). Reason: "
		                        + remarks;

		        if (trackingRemarks.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Reassignment remarks including agent details "
		                            + "must not exceed 500 characters");
		        }

		        // 15. Assign new delivery agent
		        shipment.setDeliveryAgent(newAgent);

		        // 16. Make new delivery agent unavailable
		        newAgent.setAvailabilityStatus(false);

		        // 17. Create tracking history event
		        addTrackingEvent(
		                shipment,
		                shipment.getStatus(),
		                shipment.getStatus(),
		                location,
		                trackingRemarks);

		        // 18. Persist and flush shipment reassignment
		        Shipment updatedShipment =
		                shipmentRepository.saveAndFlush(shipment);

		        // 19. Release previous delivery agent
		        releaseDeliveryAgent(oldAgent);

		        // 20. Flush previous agent availability
		        shipmentRepository.flush();

		        // 21. Convert entity into response DTO
		        ShipmentResponse response =
		                convertToResponse(updatedShipment);

		        // 22. Return response
		        return buildResponse(
		                HttpStatus.OK,
		                "Delivery agent reassigned successfully",
		                response);
		    }
		    
		    
		 // API 14 - Reassign Warehouse

		    @Transactional(isolation = Isolation.READ_COMMITTED)
		    public ResponseEntity<ResponseStructure<ShipmentResponse>>
		            reassignWarehouse(
		                    Long id,
		                    ShipmentWarehouseUpdateRequest request) {

		        // 1. Validate shipment ID
		        if (id == null || id <= 0) {
		            throw new InvalidShipmentRequestException(
		                    "Shipment ID must be positive");
		        }

		        // 2. Validate request
		        if (request == null
		                || request.getWarehouseId() == null
		                || request.getWarehouseId() <= 0) {

		            throw new InvalidShipmentRequestException(
		                    "Valid warehouse ID is required");
		        }

		        if (request.getLocation() == null
		                || request.getLocation().isBlank()
		                || request.getLocation().length() > 150) {

		            throw new InvalidShipmentRequestException(
		                    "Location must contain 1 to 150 characters");
		        }

		        if (request.getRemarks() == null
		                || request.getRemarks().isBlank()
		                || request.getRemarks().length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Remarks must contain 1 to 500 characters");
		        }

		        // 3. Fetch and lock shipment
		        Shipment shipment = shipmentRepository
		                .findByIdForUpdate(id)
		                .orElseThrow(() -> new ShipmentNotFoundException(
		                        "Shipment not found with ID: " + id));

		        // 4. Prevent terminal shipment modification
		        validateNonTerminalShipment(shipment);

		        // 5. Validate allowed shipment statuses
		        ShipmentStatus currentStatus = shipment.getStatus();

		        if (currentStatus != ShipmentStatus.ORDER_PLACED
		                && currentStatus != ShipmentStatus.PICKUP_SCHEDULED
		                && currentStatus != ShipmentStatus.PICKED_UP) {

		            throw new ShipmentConflictException(
		                    "Warehouse reassignment is not allowed "
		                    + "for shipment status: " + currentStatus);
		        }

		        // 6. Validate warehouse occupancy state
		        validateShipmentOccupancyState(shipment);

		        // 7. Validate currently assigned warehouse
		        if (shipment.getWarehouse() == null) {

		            throw new ShipmentConflictException(
		                    "Shipment does not have an assigned warehouse");
		        }

		        Long currentWarehouseId = shipment.getWarehouse().getId();

		        Long newWarehouseId = request.getWarehouseId();

		        // 8. Prevent reassignment to the same warehouse
		        if (currentWarehouseId.equals(newWarehouseId)) {

		            throw new ShipmentConflictException(
		                    "Shipment is already assigned to warehouse ID: "
		                    + newWarehouseId);
		        }

		        // 9. Lock warehouses in ascending ID order
		        Long firstWarehouseId = Math.min(
		                currentWarehouseId, newWarehouseId);

		        Long secondWarehouseId = Math.max(
		                currentWarehouseId, newWarehouseId);

		        Warehouse firstWarehouse = warehouseRepository
		                .findByIdForUpdate(firstWarehouseId)
		                .orElseThrow(() -> new WarehouseNotFoundException(
		                        "Warehouse not found with ID: "
		                        + firstWarehouseId));

		        Warehouse secondWarehouse = warehouseRepository
		                .findByIdForUpdate(secondWarehouseId)
		                .orElseThrow(() -> new WarehouseNotFoundException(
		                        "Warehouse not found with ID: "
		                        + secondWarehouseId));

		        // 10. Identify target warehouse
		        Warehouse newWarehouse =
		                firstWarehouse.getId().equals(newWarehouseId)
		                        ? firstWarehouse
		                        : secondWarehouse;

		        // 11. Validate package information
		        PackageEntity packageEntity = shipment.getPackageEntity();

		        if (packageEntity == null
		                || packageEntity.getPackageCount() == null
		                || packageEntity.getPackageCount() <= 0) {

		            throw new ShipmentConflictException(
		                    "Shipment contains invalid package information");
		        }

		        // 12. Validate shipment weight
		        BigDecimal shipmentWeight = shipment.getWeight();

		        if (shipmentWeight == null
		                || shipmentWeight.compareTo(BigDecimal.ZERO) <= 0) {

		            throw new ShipmentConflictException(
		                    "Shipment contains invalid weight");
		        }

		        // 13. Validate target warehouse inventory
		        validateWarehouseInventory(newWarehouse);

		        // 14. Validate warehouse eligibility and capacity
		        validateWarehouse(
		                newWarehouse,
		                packageEntity.getPackageCount(),
		                shipmentWeight);

		        // 15. Generate tracking remarks
		        String trackingRemarks =
		                "Warehouse reassigned from ID "
		                + currentWarehouseId
		                + " to ID "
		                + newWarehouseId
		                + ". Reason: "
		                + request.getRemarks().trim();

		        if (trackingRemarks.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Generated tracking remarks must not "
		                    + "exceed 500 characters. Shorten the remarks");
		        }

		        // 16. Reassign warehouse
		        shipment.setWarehouse(newWarehouse);

		        // Physical inventory has not been occupied
		        shipment.setWarehouseOccupied(false);

		        // 17. Record warehouse reassignment in tracking history
		        addTrackingEvent(
		                shipment,
		                currentStatus,
		                currentStatus,
		                request.getLocation().trim(),
		                trackingRemarks);

		        // 18. Save shipment and tracking history
		        Shipment updatedShipment =
		                shipmentRepository.saveAndFlush(shipment);

		        // 19. Convert entity into response DTO
		        ShipmentResponse response =
		                convertToResponse(updatedShipment);

		        // 20. Return successful response
		        return buildResponse(
		                HttpStatus.OK,
		                "Warehouse reassigned successfully",
		                response);
		    }
		    
		 // API 15 - Update Shipment Destination
		 // Helper - Resolve and validate destination update fields

		    private String resolveDestinationText(
		            String requestedValue,
		            String existingValue,
		            String fieldName,
		            int maxLength) {

		        // Preserve existing value when field is omitted
		        String finalValue = requestedValue == null
		                ? existingValue
		                : requestedValue.trim();

		        // Validate final value
		        if (finalValue == null || finalValue.isBlank()) {

		            throw new InvalidShipmentRequestException(
		                    fieldName + " must not be blank");
		        }

		        // Validate maximum length
		        if (finalValue.length() > maxLength) {

		            throw new InvalidShipmentRequestException(
		                    fieldName + " must not exceed "
		                    + maxLength + " characters");
		        }

		        return finalValue;
		    }

		    @Transactional(isolation = Isolation.READ_COMMITTED)
		    public ResponseEntity<ResponseStructure<ShipmentResponse>>
		            updateShipmentDestination(
		                    Long id,
		                    ShipmentDestinationUpdateRequest request) {

		        // 1. Validate shipment ID
		        if (id == null || id <= 0) {

		            throw new InvalidShipmentRequestException(
		                    "Shipment ID must be positive");
		        }

		        // 2. Validate request
		        if (request == null) {

		            throw new InvalidShipmentRequestException(
		                    "Destination update request is required");
		        }

		        // 3. Validate tracking location
		        if (request.getLocation() == null
		                || request.getLocation().isBlank()
		                || request.getLocation().length() > 150) {

		            throw new InvalidShipmentRequestException(
		                    "Location must contain 1 to 150 characters");
		        }

		        // 4. Validate tracking remarks
		        if (request.getRemarks() == null
		                || request.getRemarks().isBlank()
		                || request.getRemarks().length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Remarks must contain 1 to 500 characters");
		        }

		        // 5. Fetch and lock shipment
		        Shipment shipment = shipmentRepository
		                .findByIdForUpdate(id)
		                .orElseThrow(() -> new ShipmentNotFoundException(
		                        "Shipment not found with ID: " + id));

		        // 6. Prevent terminal shipment modification
		        validateNonTerminalShipment(shipment);

		        // 7. Validate allowed shipment statuses
		        ShipmentStatus currentStatus = shipment.getStatus();

		        if (currentStatus != ShipmentStatus.ORDER_PLACED
		                && currentStatus != ShipmentStatus.PICKUP_SCHEDULED
		                && currentStatus != ShipmentStatus.PICKED_UP
		                && currentStatus != ShipmentStatus.IN_WAREHOUSE) {

		            throw new ShipmentConflictException(
		                    "Destination update is not allowed "
		                    + "for shipment status: " + currentStatus);
		        }

		        // 8. Validate warehouse occupancy consistency
		        validateShipmentOccupancyState(shipment);

		        // 9. Prepare final destination information

		        String destination = resolveDestinationText(
		                request.getDestination(),
		                shipment.getDestination(),
		                "Destination",
		                100);

		        String receiverName = resolveDestinationText(
		                request.getReceiverName(),
		                shipment.getReceiverName(),
		                "Receiver name",
		                100);

		        String receiverContact = resolveDestinationText(
		                request.getReceiverContact(),
		                shipment.getReceiverContact(),
		                "Receiver contact",
		                10);

		        String deliveryAddress = resolveDestinationText(
		                request.getDeliveryAddress(),
		                shipment.getDeliveryAddress(),
		                "Delivery address",
		                255);

		        String deliveryPincode = resolveDestinationText(
		                request.getDeliveryPincode(),
		                shipment.getDeliveryPincode(),
		                "Delivery pincode",
		                6);

		        // 10. Validate final receiver contact
		        if (!receiverContact.matches("^[0-9]{10}$")) {

		            throw new InvalidShipmentRequestException(
		                    "Receiver contact must contain exactly 10 digits");
		        }

		        // 11. Validate final delivery pincode
		        if (!deliveryPincode.matches("^[0-9]{6}$")) {

		            throw new InvalidShipmentRequestException(
		                    "Delivery pincode must contain exactly 6 digits");
		        }

		        // 12. Identify changed fields

		        boolean destinationChanged = !Objects.equals(
		                shipment.getDestination(), destination);

		        boolean receiverNameChanged = !Objects.equals(
		                shipment.getReceiverName(), receiverName);

		        boolean receiverContactChanged = !Objects.equals(
		                shipment.getReceiverContact(), receiverContact);

		        boolean deliveryAddressChanged = !Objects.equals(
		                shipment.getDeliveryAddress(), deliveryAddress);

		        boolean deliveryPincodeChanged = !Objects.equals(
		                shipment.getDeliveryPincode(), deliveryPincode);

		        // 13. Prevent empty or no-op updates

		        if (!destinationChanged
		                && !receiverNameChanged
		                && !receiverContactChanged
		                && !deliveryAddressChanged
		                && !deliveryPincodeChanged) {

		            throw new InvalidShipmentRequestException(
		                    "At least one destination-related field must change");
		        }

		        // 14. Prepare tracking audit information

		        StringBuilder changedFields = new StringBuilder();

		        if (destinationChanged) {
		            changedFields.append("destination, ");
		        }

		        if (receiverNameChanged) {
		            changedFields.append("receiverName, ");
		        }

		        if (receiverContactChanged) {
		            changedFields.append("receiverContact, ");
		        }

		        if (deliveryAddressChanged) {
		            changedFields.append("deliveryAddress, ");
		        }

		        if (deliveryPincodeChanged) {
		            changedFields.append("deliveryPincode, ");
		        }

		        // Remove trailing comma and space
		        changedFields.setLength(changedFields.length() - 2);

		        String trackingRemarks =
		                "Shipment destination details updated. "
		                + "Changed fields: " + changedFields
		                + ". Reason: " + request.getRemarks().trim();

		        if (trackingRemarks.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Generated tracking remarks must not "
		                    + "exceed 500 characters. Shorten the remarks");
		        }

		        // 15. Update shipment destination information

		        shipment.setDestination(destination);
		        shipment.setReceiverName(receiverName);
		        shipment.setReceiverContact(receiverContact);
		        shipment.setDeliveryAddress(deliveryAddress);
		        shipment.setDeliveryPincode(deliveryPincode);

		        // 16. Record tracking history

		        addTrackingEvent(
		                shipment,
		                currentStatus,
		                currentStatus,
		                request.getLocation().trim(),
		                trackingRemarks);

		        // 17. Save shipment and tracking history

		        Shipment updatedShipment =
		                shipmentRepository.saveAndFlush(shipment);

		        // 18. Convert entity into response DTO

		        ShipmentResponse response =
		                convertToResponse(updatedShipment);

		        // 19. Return successful response

		        return buildResponse(
		                HttpStatus.OK,
		                "Shipment destination updated successfully",
		                response);
		    }
	
		    
		 // API 16 - Update Shipment Details
		 // Helper - Preserve existing value when omitted

		    private <T> T resolveUpdateValue(
		            T requestedValue,
		            T existingValue) {

		        return requestedValue == null
		                ? existingValue
		                : requestedValue;
		    }
		    
		 // Helper - Compare decimal values numerically

		    private boolean hasDecimalChanged(
		            BigDecimal existingValue,
		            BigDecimal newValue) {

		        if (existingValue == null || newValue == null) {

		            return !Objects.equals(existingValue, newValue);
		        }

		        return existingValue.compareTo(newValue) != 0;
		    }
		    
		 // Helper - Resolve optional text fields

		    private String resolveOptionalDetailsText(
		            String requestedValue,
		            String existingValue,
		            String fieldName) {

		        String finalValue = requestedValue == null
		                ? existingValue
		                : requestedValue.trim();

		        if (finalValue != null
		                && finalValue.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    fieldName + " must not exceed 500 characters");
		        }

		        if (requestedValue != null
		                && finalValue.isBlank()) {

		            return null;
		        }

		        return finalValue;
		    }
		    
		 // Helper - Validate decimal precision and range

		    private void validateDetailsDecimal(
		            BigDecimal value,
		            String fieldName,
		            int maxIntegerDigits) {

		        if (value == null
		                || value.compareTo(
		                        new BigDecimal("0.01")) < 0) {

		            throw new InvalidShipmentRequestException(
		                    fieldName + " must be at least 0.01");
		        }

		        int fractionDigits = Math.max(value.scale(), 0);

		        int integerDigits = Math.max(
		                value.precision() - value.scale(), 0);

		        if (fractionDigits > 2
		                || integerDigits > maxIntegerDigits) {

		            throw new InvalidShipmentRequestException(
		                    fieldName + " contains invalid decimal precision");
		        }
		    }
		    
		 // Helper - Validate final combined package state

		    private void validateFinalPackageDetails(
		            PackageType packageType,
		            Integer packageCount,
		            Boolean fragile,
		            BigDecimal length,
		            BigDecimal width,
		            BigDecimal height,
		            String description) {

		        if (packageType == null) {

		            throw new InvalidShipmentRequestException(
		                    "Package type is required");
		        }

		        if (packageCount == null || packageCount <= 0) {

		            throw new InvalidShipmentRequestException(
		                    "Package count must be positive");
		        }

		        if (fragile == null) {

		            throw new InvalidShipmentRequestException(
		                    "Fragile status is required");
		        }

		        validateDetailsDecimal(length, "Package length", 6);

		        validateDetailsDecimal(width, "Package width", 6);

		        validateDetailsDecimal(height, "Package height", 6);

		        if (description != null
		                && description.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Package description must not exceed 500 characters");
		        }
		    }
		    
		 // Helper - Validate shipment details modification stage

		    private void validateShipmentDetailsUpdateStage(
		            ShipmentStatus status,
		            boolean physicalDetailsChanged,
		            boolean administrativeDetailsChanged) {

		        boolean physicalUpdateAllowed =
		                status == ShipmentStatus.ORDER_PLACED
		                || status == ShipmentStatus.PICKUP_SCHEDULED;

		        boolean administrativeUpdateAllowed =
		                physicalUpdateAllowed
		                || status == ShipmentStatus.PICKED_UP
		                || status == ShipmentStatus.IN_WAREHOUSE
		                || status == ShipmentStatus.IN_TRANSIT;

		        if (physicalDetailsChanged && !physicalUpdateAllowed) {

		            throw new ShipmentConflictException(
		                    "Physical shipment details cannot be modified "
		                    + "for shipment status: " + status);
		        }

		        if (administrativeDetailsChanged
		                && !administrativeUpdateAllowed) {

		            throw new ShipmentConflictException(
		                    "Delivery date or special instructions "
		                    + "cannot be modified for shipment status: "
		                    + status);
		        }
		    }

		 // Helper - Validate payment amount modification policy

		    private void validatePaymentAmountModification(
		            Payment payment) {

		        PaymentStatus paymentStatus =
		                payment.getPaymentStatus();

		        if (paymentStatus != PaymentStatus.PENDING
		                && paymentStatus != PaymentStatus.FAILED) {

		            throw new ShipmentConflictException(
		                    "Payment amount cannot be modified "
		                    + "for payment status: " + paymentStatus);
		        }
		    }
		    
		 // Helper - Validate tracking location and remarks

		    private void validateDetailsTrackingInput(
		            String location,
		            String remarks) {

		        if (location == null
		                || location.isBlank()
		                || location.length() > 150) {

		            throw new InvalidShipmentRequestException(
		                    "Location must contain 1 to 150 characters");
		        }

		        if (remarks == null
		                || remarks.isBlank()
		                || remarks.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Remarks must contain 1 to 500 characters");
		        }
		    }
		    
		    
		    @Transactional(isolation = Isolation.READ_COMMITTED)
		    public ResponseEntity<ResponseStructure<ShipmentResponse>>
		            updateShipmentDetails(
		                    Long id,
		                    ShipmentDetailsUpdateRequest request) {

		        // 1. Validate request
		        if (id == null || id <= 0) {
		            throw new InvalidShipmentRequestException(
		                    "Shipment ID must be positive");
		        }

		        if (request == null) {
		            throw new InvalidShipmentRequestException(
		                    "Shipment details update request is required");
		        }

		        validateDetailsTrackingInput(
		                request.getLocation(),
		                request.getRemarks());

		        // 2. Fetch and lock shipment
		        Shipment shipment = shipmentRepository
		                .findByIdForUpdate(id)
		                .orElseThrow(() -> new ShipmentNotFoundException(
		                        "Shipment not found with ID: " + id));

		        // 3. Validate shipment lifecycle
		        validateNonTerminalShipment(shipment);
		        validateShipmentOccupancyState(shipment);

		        ShipmentStatus currentStatus = shipment.getStatus();

		        // 4. Fetch existing package and payment
		        PackageEntity existingPackage = shipment.getPackageEntity();

		        Payment payment = shipment.getPayment();

		        if (existingPackage == null) {
		            throw new ShipmentConflictException(
		                    "Shipment package information is missing");
		        }

		        if (payment == null || payment.getPaymentStatus() == null) {
		            throw new ShipmentConflictException(
		                    "Shipment payment information is invalid");
		        }

		        // 5. Resolve final shipment values
		        BigDecimal finalWeight = resolveUpdateValue(
		                request.getWeight(),
		                shipment.getWeight());

		        LocalDate finalDeliveryDate = resolveUpdateValue(
		                request.getDeliveryDate(),
		                shipment.getDeliveryDate());

		        String finalInstructions = resolveOptionalDetailsText(
		                request.getSpecialInstructions(),
		                shipment.getSpecialInstructions(),
		                "Special instructions");

		        // 6. Resolve final package values
		        PackageUpdateRequest packageRequest =
		                request.getPackageEntity();

		        PackageType finalPackageType =
		                existingPackage.getPackageType();

		        Integer finalPackageCount =
		                existingPackage.getPackageCount();

		        Boolean finalFragile =
		                existingPackage.getFragile();

		        BigDecimal finalLength =
		                existingPackage.getLength();

		        BigDecimal finalWidth =
		                existingPackage.getWidth();

		        BigDecimal finalHeight =
		                existingPackage.getHeight();

		        String finalDescription =
		                existingPackage.getDescription();

		        if (packageRequest != null) {

		            finalPackageType = resolveUpdateValue(
		                    packageRequest.getPackageType(),
		                    finalPackageType);

		            finalPackageCount = resolveUpdateValue(
		                    packageRequest.getPackageCount(),
		                    finalPackageCount);

		            finalFragile = resolveUpdateValue(
		                    packageRequest.getFragile(),
		                    finalFragile);

		            finalLength = resolveUpdateValue(
		                    packageRequest.getLength(),
		                    finalLength);

		            finalWidth = resolveUpdateValue(
		                    packageRequest.getWidth(),
		                    finalWidth);

		            finalHeight = resolveUpdateValue(
		                    packageRequest.getHeight(),
		                    finalHeight);

		            finalDescription = resolveOptionalDetailsText(
		                    packageRequest.getDescription(),
		                    finalDescription,
		                    "Package description");
		        }

		        // 7. Validate final shipment weight
		        validateDetailsDecimal(
		                finalWeight, "Shipment weight", 10);

		        // 8. Validate final package information
		        validateFinalPackageDetails(
		                finalPackageType,
		                finalPackageCount,
		                finalFragile,
		                finalLength,
		                finalWidth,
		                finalHeight,
		                finalDescription);

		        if (finalDeliveryDate == null) {
		            throw new InvalidShipmentRequestException(
		                    "Delivery date is required");
		        }

		        // 9. Detect actual shipment changes
		        boolean weightChanged = hasDecimalChanged(
		                shipment.getWeight(), finalWeight);

		        boolean deliveryDateChanged = !Objects.equals(
		                shipment.getDeliveryDate(), finalDeliveryDate);

		        boolean instructionsChanged = !Objects.equals(
		                shipment.getSpecialInstructions(),
		                finalInstructions);

		        // 10. Detect actual package changes
		        boolean packageTypeChanged = !Objects.equals(
		                existingPackage.getPackageType(),
		                finalPackageType);

		        boolean packageCountChanged = !Objects.equals(
		                existingPackage.getPackageCount(),
		                finalPackageCount);

		        boolean fragileChanged = !Objects.equals(
		                existingPackage.getFragile(),
		                finalFragile);

		        boolean lengthChanged = hasDecimalChanged(
		                existingPackage.getLength(), finalLength);

		        boolean widthChanged = hasDecimalChanged(
		                existingPackage.getWidth(), finalWidth);

		        boolean heightChanged = hasDecimalChanged(
		                existingPackage.getHeight(), finalHeight);

		        boolean descriptionChanged = !Objects.equals(
		                existingPackage.getDescription(),
		                finalDescription);

		        boolean packageChanged =
		                packageTypeChanged
		                || packageCountChanged
		                || fragileChanged
		                || lengthChanged
		                || widthChanged
		                || heightChanged
		                || descriptionChanged;

		        boolean physicalDetailsChanged =
		                weightChanged || packageChanged;

		        boolean administrativeDetailsChanged =
		                deliveryDateChanged || instructionsChanged;

		        // 11. Reject no-op updates
		        if (!physicalDetailsChanged
		                && !administrativeDetailsChanged) {

		            throw new InvalidShipmentRequestException(
		                    "At least one shipment detail must change");
		        }

		        // 12. Validate permitted modification stages
		        validateShipmentDetailsUpdateStage(
		                currentStatus,
		                physicalDetailsChanged,
		                administrativeDetailsChanged);

		        // 13. Validate changed delivery date
		        if (deliveryDateChanged
		                && finalDeliveryDate.isBefore(LocalDate.now())) {

		            throw new InvalidShipmentRequestException(
		                    "Delivery date must be today or a future date");
		        }

		        // 14. Recheck warehouse capacity for physical changes
		        if (physicalDetailsChanged) {

		            if (Boolean.TRUE.equals(
		                    shipment.getWarehouseOccupied())) {

		                throw new ShipmentConflictException(
		                        "Physical details cannot be modified "
		                        + "while shipment occupies warehouse inventory");
		            }

		            if (shipment.getWarehouse() == null) {

		                throw new ShipmentConflictException(
		                        "Shipment does not have an assigned warehouse");
		            }

		            Long warehouseId = shipment.getWarehouse().getId();

		            Warehouse warehouse = warehouseRepository
		                    .findByIdForUpdate(warehouseId)
		                    .orElseThrow(() -> new WarehouseNotFoundException(
		                            "Warehouse not found with ID: "
		                            + warehouseId));

		            validateWarehouseInventory(warehouse);

		            validateWarehouse(
		                    warehouse,
		                    finalPackageCount,
		                    finalWeight);
		        }

		        // 15. Prepare payment recalculation
		        boolean pricingInputsChanged =
		                weightChanged || fragileChanged;

		        BigDecimal finalPaymentAmount = payment.getAmount();

		        if (finalPaymentAmount == null
		                || finalPaymentAmount.compareTo(
		                        BigDecimal.ZERO) <= 0) {

		            throw new ShipmentConflictException(
		                    "Shipment payment amount is invalid");
		        }

		        boolean paymentAmountChanged = false;

		        if (pricingInputsChanged) {

		            BigDecimal recalculatedAmount =
		                    calculateShipmentCharges(
		                            finalWeight,
		                            finalFragile);

		            paymentAmountChanged = hasDecimalChanged(
		                    payment.getAmount(),
		                    recalculatedAmount);

		            if (paymentAmountChanged) {

		                validatePaymentAmountModification(payment);

		                finalPaymentAmount = recalculatedAmount;
		            }
		        }

		        // 16. Prepare changed field audit information
		        List<String> changedFields = new ArrayList<>();

		        if (weightChanged) {
		            changedFields.add("weight");
		        }

		        if (deliveryDateChanged) {
		            changedFields.add("deliveryDate");
		        }

		        if (instructionsChanged) {
		            changedFields.add("specialInstructions");
		        }

		        if (packageTypeChanged) {
		            changedFields.add("packageType");
		        }

		        if (packageCountChanged) {
		            changedFields.add("packageCount");
		        }

		        if (fragileChanged) {
		            changedFields.add("fragile");
		        }

		        if (lengthChanged) {
		            changedFields.add("length");
		        }

		        if (widthChanged) {
		            changedFields.add("width");
		        }

		        if (heightChanged) {
		            changedFields.add("height");
		        }

		        if (descriptionChanged) {
		            changedFields.add("description");
		        }

		        if (paymentAmountChanged) {
		            changedFields.add("paymentAmount");
		        }

		        // 17. Generate tracking remarks
		        String trackingRemarks =
		                "Shipment details updated. Changed fields: "
		                + String.join(", ", changedFields);

		        if (paymentAmountChanged) {

		            trackingRemarks +=
		                    ". Amount changed from "
		                    + payment.getAmount().toPlainString()
		                    + " to "
		                    + finalPaymentAmount.toPlainString();
		        }

		        trackingRemarks +=
		                ". Reason: " + request.getRemarks().trim();

		        if (trackingRemarks.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Generated tracking remarks must not "
		                    + "exceed 500 characters. Shorten the remarks");
		        }

		        // 18. Apply shipment changes
		        shipment.setWeight(finalWeight);
		        shipment.setDeliveryDate(finalDeliveryDate);
		        shipment.setSpecialInstructions(finalInstructions);

		        // 19. Apply package changes
		        if (packageChanged) {

		            existingPackage.setPackageType(finalPackageType);
		            existingPackage.setPackageCount(finalPackageCount);
		            existingPackage.setFragile(finalFragile);
		            existingPackage.setLength(finalLength);
		            existingPackage.setWidth(finalWidth);
		            existingPackage.setHeight(finalHeight);
		            existingPackage.setDescription(finalDescription);
		        }

		        // 20. Apply payment amount change
		        if (paymentAmountChanged) {

		            payment.setAmount(finalPaymentAmount);
		        }

		        // 21. Record tracking history
		        addTrackingEvent(
		                shipment,
		                currentStatus,
		                currentStatus,
		                request.getLocation().trim(),
		                trackingRemarks);

		        // 22. Save shipment aggregate
		        Shipment updatedShipment =
		                shipmentRepository.saveAndFlush(shipment);

		        // 23. Convert entity into response DTO
		        ShipmentResponse response =
		                convertToResponse(updatedShipment);

		        // 24. Return successful response
		        return buildResponse(
		                HttpStatus.OK,
		                "Shipment details updated successfully",
		                response);
		    }
		    
// API 17 - Cancel Shipment
		 // Helper - Execute shared shipment cancellation business logic

    private ShipmentResponse executeShipmentCancellation(
            Long id,
            String cancellationReason,
            String location) {

        return executeShipmentCancellation(
                id, cancellationReason, location, null);
    }


    private ShipmentResponse executeShipmentCancellation(
            Long id,
            String cancellationReason,
            String location,
            AccountPrincipal principal) {

		        // 1. Validate cancellation request
		        validateShipmentCancellationInput(
		                id,
		                cancellationReason,
		                location);

		        // 2. Normalize cancellation input
		        String normalizedReason = cancellationReason.trim();

		        String normalizedLocation = location.trim();

		        // 3. Fetch and lock shipment
		        Shipment shipment = shipmentRepository
		                .findByIdForUpdate(id)
		                .orElseThrow(() -> new ShipmentNotFoundException(
		                        principal == null
                                ? "Shipment not found with ID: " + id
                                : "Shipment not found"));

        // Verify customer ownership and account while the shipment is locked.
        if (principal != null) {
            shipmentAccessPolicy.requireShipmentAccess(shipment, principal);
            businessProfileSecurityService.validateLockedSelfAccount(principal);
        }

		        // 4. Prevent terminal shipment modification
		        validateNonTerminalShipment(shipment);

		        // 5. Validate cancellation eligibility
		        validateShipmentCancellationStage(shipment);

		        // 6. Validate warehouse occupancy consistency
		        validateShipmentOccupancyState(shipment);

		        // 7. Ensure shipment does not occupy warehouse inventory
		        if (Boolean.TRUE.equals(
		                shipment.getWarehouseOccupied())) {

		            throw new ShipmentConflictException(
		                    "Shipment cannot be cancelled while "
		                    + "occupying warehouse inventory");
		        }

		        // 8. Preserve previous shipment status
		        ShipmentStatus previousStatus = shipment.getStatus();

		        // 9. Fetch and lock assigned delivery agent
		        DeliveryAgent deliveryAgent =
		                lockAssignedDeliveryAgent(shipment);

		        // 10. Capture cancellation timestamp
		        LocalDateTime currentTime = LocalDateTime.now();

		        // 11. Apply payment cancellation or refund policy
		        processCancellationOrReturnPayment(shipment);

		        // 12. Update shipment cancellation information
		        shipment.setStatus(ShipmentStatus.CANCELLED);

		        shipment.setCancelledAt(currentTime);

		        shipment.setCancellationReason(normalizedReason);

		        // 13. Record cancellation tracking event
		        addTrackingEvent(
		                shipment,
		                previousStatus,
		                ShipmentStatus.CANCELLED,
		                normalizedLocation,
		                normalizedReason);

		        // 14. Save and flush shipment changes
		        Shipment cancelledShipment =
		                shipmentRepository.saveAndFlush(shipment);

		        // 15. Release delivery agent if eligible
		        releaseDeliveryAgent(deliveryAgent);

		        // 16. Flush delivery agent availability changes
		        deliveryAgentRepository.flush();

		        // 17. Convert entity into response DTO
		        return convertToResponse(cancelledShipment);
		    }
		    
		 // Helper - Validate shipment cancellation input

		    private void validateShipmentCancellationInput(
		            Long id,
		            String cancellationReason,
		            String location) {

		        if (id == null || id <= 0) {

		            throw new InvalidShipmentRequestException(
		                    "Shipment ID must be positive");
		        }

		        if (cancellationReason == null
		                || cancellationReason.isBlank()
		                || cancellationReason.length() > 500) {

		            throw new InvalidShipmentRequestException(
		                    "Cancellation reason must contain "
		                    + "1 to 500 characters");
		        }

		        if (location == null
		                || location.isBlank()
		                || location.length() > 150) {

		            throw new InvalidShipmentRequestException(
		                    "Location must contain 1 to 150 characters");
		        }
		    }
		    
		 // Helper - Validate shipment cancellation eligibility

		    private void validateShipmentCancellationStage(
		            Shipment shipment) {

		        ShipmentStatus currentStatus = shipment.getStatus();

		        if (currentStatus != ShipmentStatus.ORDER_PLACED
		                && currentStatus != ShipmentStatus.PICKUP_SCHEDULED) {

		            throw new ShipmentConflictException(
		                    "Shipment cancellation is not allowed "
		                    + "for shipment status: " + currentStatus);
		        }
		    }
		    
		    @Transactional(isolation = Isolation.READ_COMMITTED)
		    public ResponseEntity<ResponseStructure<ShipmentResponse>>
		            cancelShipment(
		                    Long id,
		                    ShipmentCancellationRequest request) {

		        // Validate request
		        if (request == null) {

		            throw new InvalidShipmentRequestException(
		                    "Shipment cancellation request is required");
		        }

		        // Execute reusable cancellation business logic
		        ShipmentResponse response = executeShipmentCancellation(
		                id,
		                request.getCancellationReason(),
		                request.getLocation());

		        // Return successful response
		        return buildResponse(
		                HttpStatus.OK,
		                "Shipment cancelled successfully",
		                response);
		    }
		    
    // Authorized shipment cancellation
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            cancelAuthorizedShipment(
                    Long id,
                    ShipmentCancellationRequest request,
                    AccountPrincipal principal) {

        UserRole role = shipmentAccessPolicy.requireBusinessRole(principal);

        if (shipmentAccessPolicy.isStaff(principal)) {
            return cancelShipment(id, request);
        }

        if (role != UserRole.CUSTOMER) {
            throw new AccessDeniedException("Access denied");
        }

        if (request == null) {
            throw new InvalidShipmentRequestException(
                    "Shipment cancellation request is required");
        }

        businessProfileSecurityService.lockAccountManagement();

        ShipmentResponse response = executeShipmentCancellation(
                id,
                request.getCancellationReason(),
                request.getLocation(),
                principal);

        return buildResponse(
                HttpStatus.OK,
                "Shipment cancelled successfully",
                response);
    }


		 // API 18 - Logical Delete Shipment

		    @Transactional(isolation = Isolation.READ_COMMITTED)
		    public ResponseEntity<ResponseStructure<ShipmentResponse>>
		            deleteShipment(
		                    Long id,
		                    String reason,
		                    String location) {

		        // 1. Execute shared shipment cancellation logic
		        ShipmentResponse response =
		                executeShipmentCancellation(
		                        id,
		                        reason,
		                        location);

		        // 2. Return successful response
		        return buildResponse(
		                HttpStatus.OK,
		                "Shipment logically deleted successfully",
		                response);
		    }
		    
		 // ================================
		 // Shipment Security - Read Access
		 // ================================

		 // 1. Get Authorized Shipment By ID

		 @Transactional(readOnly = true)
		 public ResponseEntity<ResponseStructure<ShipmentResponse>>
		         getAuthorizedShipmentById(
		                 Long id,
		                 AccountPrincipal principal) {

		     shipmentAccessPolicy.requireBusinessRole(principal);

		     if (id == null || id <= 0) {
		         throw new InvalidShipmentRequestException(
		                 "Shipment ID must be greater than zero");
		     }

		     Shipment shipment = shipmentRepository.findById(id)
		             .orElseThrow(() ->
		                     new ShipmentNotFoundException(
		                             "Shipment not found"));

		     shipmentAccessPolicy.requireShipmentAccess(
		             shipment, principal);

		     return buildResponse(
		             HttpStatus.OK,
		             "Shipment fetched successfully",
		             convertToAuthorizedResponse(shipment, principal));
		 }


		 // 2. Get Authorized Shipment By Tracking Number

		 @Transactional(readOnly = true)
		 public ResponseEntity<ResponseStructure<ShipmentResponse>>
		         getAuthorizedShipmentByTrackingNo(
		                 String trackingNo,
		                 AccountPrincipal principal) {

		     shipmentAccessPolicy.requireBusinessRole(principal);

		     if (trackingNo == null || trackingNo.isBlank()) {

		         throw new InvalidShipmentRequestException(
		                 "Tracking number must not be empty");
		     }

		     String normalizedTrackingNo = trackingNo.trim()
		             .toUpperCase(Locale.ROOT);

		     Shipment shipment = shipmentRepository
		             .findByTrackingNo(normalizedTrackingNo)
		             .orElseThrow(() ->
		                     new ShipmentNotFoundException(
		                             "Shipment not found"));

		     shipmentAccessPolicy.requireShipmentAccess(
		             shipment, principal);

		     return buildResponse(
		             HttpStatus.OK,
		             "Shipment fetched successfully",
		             convertToAuthorizedResponse(shipment, principal));
		 }


		 // 3. Get Authorized Customer Shipments

		 @Transactional(readOnly = true)
		 public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
		         getAuthorizedShipmentsByCustomerId(
		                 Long customerId,
		                 AccountPrincipal principal) {

		     shipmentAccessPolicy.requireCustomerScope(
		             customerId, principal);

		     return getShipmentsByCustomerId(customerId);
		 }


		 // 4. Get Authorized Delivery Agent Shipments

		 @Transactional(readOnly = true)
		 public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
		         getAuthorizedShipmentsByDeliveryAgentId(
		                 Long agentId,
		                 AccountPrincipal principal) {

		     shipmentAccessPolicy.requireDeliveryAgentScope(
		             agentId, principal);

		     if (shipmentAccessPolicy.isStaff(principal)) {

		         return getShipmentsByDeliveryAgentId(agentId);
		     }

		     List<ShipmentResponse> responses = shipmentRepository
		             .findByDeliveryAgent_IdOrderByIdAsc(agentId)
		             .stream()
		             .map(shipment ->
		                     convertToAuthorizedResponse(
		                             shipment, principal))
		             .toList();

		     return buildResponse(
		             HttpStatus.OK,
		             "Delivery agent shipments fetched successfully",
		             responses);
		 }


		 // 5. Role-Based Shipment Response

		 private ShipmentResponse convertToAuthorizedResponse(
		         Shipment shipment,
		         AccountPrincipal principal) {

		     shipmentAccessPolicy.requireShipmentAccess(
		             shipment, principal);

		     if (principal.getRole() == UserRole.DELIVERY_AGENT) {

		         return convertToDeliveryAgentResponse(shipment);
		     }

		     return convertToResponse(shipment);
		 }


		 // 6. Restricted Delivery Agent Response

		 private ShipmentResponse convertToDeliveryAgentResponse(
		         Shipment shipment) {

		     ShipmentResponse response = new ShipmentResponse();

		     ShipmentStatus status = shipment.getStatus();

		     // Basic shipment information

		     response.setId(shipment.getId());
		     response.setTrackingNo(shipment.getTrackingNo());
		     response.setWeight(shipment.getWeight());
		     response.setDeliveryDate(shipment.getDeliveryDate());
		     response.setStatus(status);

		     response.setCreatedAt(shipment.getCreatedAt());
		     response.setUpdatedAt(shipment.getUpdatedAt());
		     response.setPickedUpAt(shipment.getPickedUpAt());
		     response.setDeliveredAt(shipment.getDeliveredAt());

		     // Completed shipments: limited history only

		     if (TERMINAL_STATUSES.contains(status)) {
		         return response;
		     }

		     // Operational information

		     response.setSource(shipment.getSource());
		     response.setDestination(shipment.getDestination());

		     response.setWarehouseId(
		             shipment.getWarehouse().getId());

		     response.setWarehouseName(
		             shipment.getWarehouse().getWarehouseName());

		     response.setWarehouseCode(
		             shipment.getWarehouse().getWarehouseCode());

		     // Sender information during pickup or return

		     if (status == ShipmentStatus.ORDER_PLACED
		             || status == ShipmentStatus.PICKUP_SCHEDULED
		             || status == ShipmentStatus.RETURN_IN_TRANSIT) {

		         response.setSenderName(shipment.getSenderName());
		         response.setSenderContact(shipment.getSenderContact());
		         response.setPickupAddress(shipment.getPickupAddress());
		         response.setPickupPincode(shipment.getPickupPincode());
		     }

		     // Receiver information during delivery

		     if (status == ShipmentStatus.IN_TRANSIT
		             || status == ShipmentStatus.OUT_FOR_DELIVERY
		             || status == ShipmentStatus.DELIVERY_FAILED) {

		         response.setReceiverName(shipment.getReceiverName());
		         response.setReceiverContact(shipment.getReceiverContact());
		         response.setDeliveryAddress(shipment.getDeliveryAddress());
		         response.setDeliveryPincode(shipment.getDeliveryPincode());
		     }

		     return response;
		 }  
		 

}
