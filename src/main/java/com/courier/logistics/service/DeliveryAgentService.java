
package com.courier.logistics.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import com.courier.logistics.dto.DeliveryAgentSelfUpdateRequest;

import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.BusinessProfileSecurityService;
import com.courier.logistics.security.BusinessProfileSecurityService.AccessMode;

import com.courier.logistics.dto.DeliveryAgentAvailabilityRequest;
import com.courier.logistics.dto.DeliveryAgentRatingRequest;
import com.courier.logistics.dto.DeliveryAgentRequest;
import com.courier.logistics.dto.DeliveryAgentResponse;
import com.courier.logistics.dto.DeliveryAgentUpdateRequest;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.entity.DeliveryAgent;
import com.courier.logistics.enums.ShipmentStatus;
import com.courier.logistics.exception.DeliveryAgentAlreadyExistsException;
import com.courier.logistics.exception.DeliveryAgentAlreadyInactiveException;
import com.courier.logistics.exception.DeliveryAgentConflictException;
import com.courier.logistics.exception.IdNotFoundException;
import com.courier.logistics.exception.InvalidDeliveryAgentUpdateException;
import com.courier.logistics.exception.InvalidRatingException;
import com.courier.logistics.exception.InvalidSortDirectionException;
import com.courier.logistics.exception.NoDeliveryAgentFoundException;
import com.courier.logistics.repository.DeliveryAgentRepository;
import com.courier.logistics.repository.ShipmentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DeliveryAgentService {

    private final DeliveryAgentRepository deliveryAgentRepository;
    private final ShipmentRepository shipmentRepository;
    private final BusinessProfileSecurityService businessProfileSecurityService;
    
    private static final Set<ShipmentStatus> TERMINAL_STATUSES =
            Set.of(
                    ShipmentStatus.DELIVERED,
                    ShipmentStatus.CANCELLED,
                    ShipmentStatus.RETURNED
            );


    // =====================================================
    // 1. Create Delivery Agent
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<DeliveryAgentResponse> createDeliveryAgent(
            DeliveryAgentRequest request) {

        String name = request.getName().trim();
        String email = normalizeEmail(request.getEmail());
        String contact = request.getContact().trim();
        String vehicleNumber = normalizeUpperCase(request.getVehicleNumber());
        String licenseNumber = normalizeUpperCase(request.getLicenseNumber());

        validateCreateDuplicates(
                email, contact, vehicleNumber, licenseNumber);

        DeliveryAgent agent = new DeliveryAgent();

        agent.setName(name);
        agent.setEmail(email);
        agent.setContact(contact);
        agent.setVehicleNumber(vehicleNumber);
        agent.setVehicleType(request.getVehicleType());
        agent.setLicenseNumber(licenseNumber);

        agent.setAvailabilityStatus(false);
        agent.setRating(0.0);
        agent.setActive(true);

        DeliveryAgent savedAgent =
                deliveryAgentRepository.saveAndFlush(agent);

        return buildResponse(
                HttpStatus.CREATED,
                "Delivery agent created successfully",
                convertToResponse(savedAgent));
    }


    // =====================================================
    // 2. Get All Delivery Agents
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<List<DeliveryAgentResponse>>
            getAllDeliveryAgents() {

        List<DeliveryAgent> agents =
                deliveryAgentRepository.findAll();

        return buildResponse(
                HttpStatus.OK,
                "Delivery agents retrieved successfully",
                convertToResponseList(agents));
    }


    // =====================================================
    // 3. Get Delivery Agent By ID
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<DeliveryAgentResponse>
            getDeliveryAgentById(Long id) {

        DeliveryAgent agent = findAgentById(id);

        return buildResponse(
                HttpStatus.OK,
                "Delivery agent retrieved successfully",
                convertToResponse(agent));
    }


    // =====================================================
    // 4. Get Delivery Agent By Email
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<DeliveryAgentResponse>
            getDeliveryAgentByEmail(String email) {

        String normalizedEmail = normalizeEmail(email);

        DeliveryAgent agent = deliveryAgentRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() -> new NoDeliveryAgentFoundException(
                        "Delivery agent not found with email: "
                                + normalizedEmail));

        return buildResponse(
                HttpStatus.OK,
                "Delivery agent retrieved successfully",
                convertToResponse(agent));
    }


    // =====================================================
    // 5. Get Delivery Agent By Contact
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<DeliveryAgentResponse>
            getDeliveryAgentByContact(String contact) {

        String normalizedContact = contact.trim();

        DeliveryAgent agent = deliveryAgentRepository
                .findByContact(normalizedContact)
                .orElseThrow(() -> new NoDeliveryAgentFoundException(
                        "Delivery agent not found with contact: "
                                + normalizedContact));

        return buildResponse(
                HttpStatus.OK,
                "Delivery agent retrieved successfully",
                convertToResponse(agent));
    }


    // =====================================================
    // 6. Get Delivery Agent By Vehicle Number
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<DeliveryAgentResponse>
            getDeliveryAgentByVehicleNumber(String vehicleNumber) {

        String normalizedVehicleNumber =
                normalizeUpperCase(vehicleNumber);

        DeliveryAgent agent = deliveryAgentRepository
                .findByVehicleNumber(normalizedVehicleNumber)
                .orElseThrow(() -> new NoDeliveryAgentFoundException(
                        "Delivery agent not found with vehicle number: "
                                + normalizedVehicleNumber));

        return buildResponse(
                HttpStatus.OK,
                "Delivery agent retrieved successfully",
                convertToResponse(agent));
    }


    // =====================================================
    // 7. Get Delivery Agents By Rating Greater Than
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<List<DeliveryAgentResponse>>
            getDeliveryAgentsByRatingGreaterThan(Double rating) {

        validateRating(rating);

        List<DeliveryAgent> agents =
                deliveryAgentRepository.findByRatingGreaterThan(rating);

        return buildResponse(
                HttpStatus.OK,
                "Delivery agents retrieved successfully",
                convertToResponseList(agents));
    }


    // =====================================================
    // 8. Get Delivery Agents Sorted By Rating
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<List<DeliveryAgentResponse>>
            getDeliveryAgentsSortedByRating(String direction) {

        Sort.Direction sortDirection =
                resolveSortDirection(direction);

        List<DeliveryAgent> agents =
                deliveryAgentRepository.findAll(
                        Sort.by(sortDirection, "rating"));

        return buildResponse(
                HttpStatus.OK,
                "Delivery agents sorted by rating successfully",
                convertToResponseList(agents));
    }


    // =====================================================
    // 9. PUT Update Delivery Agent
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<DeliveryAgentResponse> updateDeliveryAgent(
            Long id, DeliveryAgentRequest request) {

        String name = request.getName().trim();
        String email = normalizeEmail(request.getEmail());
        String contact = request.getContact().trim();
        String vehicleNumber = normalizeUpperCase(request.getVehicleNumber());
        String licenseNumber = normalizeUpperCase(request.getLicenseNumber());

        DeliveryAgent agent = lockAgentForUpdate(id);

        validateEmailForUpdate(email, id);
        validateContactForUpdate(contact, id);
        validateVehicleNumberForUpdate(vehicleNumber, id);
        validateLicenseNumberForUpdate(licenseNumber, id);

        agent.setName(name);
        agent.setEmail(email);
        agent.setContact(contact);
        agent.setVehicleNumber(vehicleNumber);
        agent.setVehicleType(request.getVehicleType());
        agent.setLicenseNumber(licenseNumber);

        return saveAndBuildAgentResponse(
                agent,
                "Delivery agent updated successfully");
    }


    // =====================================================
    // 10. PATCH Update Delivery Agent
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<DeliveryAgentResponse> patchDeliveryAgent(
            Long id, DeliveryAgentUpdateRequest request) {

        DeliveryAgent agent = lockAgentForUpdate(id);

        validatePatchRequest(request);

        // Update name
        if (request.getName() != null) {

            agent.setName(
                    validateAndTrim(request.getName(), "Name"));
        }

        // Update email
        if (request.getEmail() != null) {

            String email = normalizeEmail(
                    validateAndTrim(request.getEmail(), "Email"));

            validateEmailForUpdate(email, id);

            agent.setEmail(email);
        }

        // Update contact
        if (request.getContact() != null) {

            String contact =
                    validateAndTrim(request.getContact(), "Contact");

            validateContactForUpdate(contact, id);

            agent.setContact(contact);
        }

        // Update vehicle number
        if (request.getVehicleNumber() != null) {

            String vehicleNumber = normalizeUpperCase(
                    validateAndTrim(
                            request.getVehicleNumber(), "Vehicle number"));

            validateVehicleNumberForUpdate(vehicleNumber, id);

            agent.setVehicleNumber(vehicleNumber);
        }

        // Update vehicle type
        if (request.getVehicleType() != null) {

            agent.setVehicleType(request.getVehicleType());
        }

        // Update license number
        if (request.getLicenseNumber() != null) {

            String licenseNumber = normalizeUpperCase(
                    validateAndTrim(
                            request.getLicenseNumber(), "License number"));

            validateLicenseNumberForUpdate(licenseNumber, id);

            agent.setLicenseNumber(licenseNumber);
        }

        return saveAndBuildAgentResponse(
                agent,
                "Delivery agent updated successfully");
    }


    // =====================================================
    // 11. Update Delivery Agent Availability
    // Integration Fix 02
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<DeliveryAgentResponse> updateAvailability(
            Long id, DeliveryAgentAvailabilityRequest request) {

        if (request == null
                || request.getAvailabilityStatus() == null) {

            throw new InvalidDeliveryAgentUpdateException(
                    "Availability status is required");
        }

        DeliveryAgent agent = lockAgentForUpdate(id);

        boolean requestedAvailability =
                request.getAvailabilityStatus();

        validateDeliveryAgentAvailability(
                agent, requestedAvailability);

        agent.setAvailabilityStatus(requestedAvailability);

        return saveAndBuildAgentResponse(
                agent,
                "Delivery agent availability updated successfully");
    }


    // =====================================================
    // 12. Update Delivery Agent Rating
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<DeliveryAgentResponse>
            updateDeliveryAgentRating(
                    Long id, DeliveryAgentRatingRequest request) {

        DeliveryAgent agent = lockAgentById(id);

        if (request == null) {

            throw new InvalidRatingException(
                    "Rating must be between 0.0 and 5.0");
        }

        validateRating(request.getRating());

        agent.setRating(request.getRating());

        return saveAndBuildAgentResponse(
                agent,
                "Delivery agent rating updated successfully");
    }


    // =====================================================
    // 13. Soft Delete Delivery Agent
    // =====================================================


    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<String> softDeleteDeliveryAgent(
            Long id) {

        // 1. Acquire account lifecycle lock.

        businessProfileSecurityService
                .lockAccountManagement();

        // 2. Lock delivery agent.

        DeliveryAgent agent = lockAgentById(id);

        // 3. Validate current state.

        if (!agent.isActive()) {

            throw new DeliveryAgentAlreadyInactiveException(
                    "Delivery agent is already inactive with id: " + id);
        }

        // 4. Preserve existing shipment assignment protection.

        validateDeliveryAgentDeactivation(agent);

        // 5. Perform soft deletion.

        agent.setActive(false);

        agent.setAvailabilityStatus(false);

        deliveryAgentRepository.saveAndFlush(agent);

        // 6. Revoke linked authentication account.

        businessProfileSecurityService
                .revokeDeliveryAgentAccount(id);

        // 7. Return response.

        return buildResponse(
                HttpStatus.OK,
                "Delivery agent deactivated successfully",
                "Delivery agent with ID " + id
                        + " has been deactivated successfully");
    }


    // =====================================================
    // PRIVATE REUSABLE HELPER METHODS
    // =====================================================


    // Helper 1 - Convert Entity to Response DTO

    private DeliveryAgentResponse convertToResponse(
            DeliveryAgent agent) {

        DeliveryAgentResponse response =
                new DeliveryAgentResponse();

        response.setId(agent.getId());
        response.setName(agent.getName());
        response.setEmail(agent.getEmail());
        response.setContact(agent.getContact());
        response.setVehicleNumber(agent.getVehicleNumber());
        response.setVehicleType(agent.getVehicleType());
        response.setLicenseNumber(agent.getLicenseNumber());
        response.setAvailabilityStatus(agent.isAvailabilityStatus());
        response.setRating(agent.getRating());
        response.setActive(agent.isActive());

        return response;
    }


    // Helper 2 - Convert Entity List to Response DTO List

    private List<DeliveryAgentResponse> convertToResponseList(
            List<DeliveryAgent> agents) {

        return agents.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }


    // Helper 3 - Generic Response Builder

    private <T> ResponseStructure<T> buildResponse(
            HttpStatus status, String message, T data) {

        ResponseStructure<T> response =
                new ResponseStructure<>();

        response.setStatusCode(status.value());
        response.setMessage(message);
        response.setData(data);

        return response;
    }


    // Helper 4 - Save Agent and Build Response

    private ResponseStructure<DeliveryAgentResponse>
            saveAndBuildAgentResponse(
                    DeliveryAgent agent, String message) {

        DeliveryAgent savedAgent =
                deliveryAgentRepository.saveAndFlush(agent);

        return buildResponse(
                HttpStatus.OK,
                message,
                convertToResponse(savedAgent));
    }


    // Helper 5 - Find Agent By ID

    private DeliveryAgent findAgentById(Long id) {

        return deliveryAgentRepository.findById(id)
                .orElseThrow(() -> new IdNotFoundException(
                        "Delivery agent not found with ID: " + id));
    }


    // Helper 6 - Lock Agent By ID

    private DeliveryAgent lockAgentById(Long id) {

        return deliveryAgentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IdNotFoundException(
                        "Delivery agent not found with id: " + id));
    }


    // Helper 7 - Lock Agent for PUT, PATCH and Availability

    private DeliveryAgent lockAgentForUpdate(Long id) {

        return deliveryAgentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NoDeliveryAgentFoundException(
                        "Delivery agent not found with ID: " + id));
    }


    // Helper 8 - Normalize Email

    private String normalizeEmail(String email) {

        return email.trim().toLowerCase(Locale.ROOT);
    }


    // Helper 9 - Normalize Vehicle and License Numbers

    private String normalizeUpperCase(String value) {

        return value.trim().toUpperCase(Locale.ROOT);
    }


    // Helper 10 - Validate and Trim Text

    private String validateAndTrim(
            String value, String fieldName) {

        if (value == null || value.isBlank()) {

            throw new InvalidDeliveryAgentUpdateException(
                    fieldName + " cannot be blank");
        }

        return value.trim();
    }


    // Helper 11 - Validate Duplicate Fields During Creation

    private void validateCreateDuplicates(
            String email,
            String contact,
            String vehicleNumber,
            String licenseNumber) {

        if (deliveryAgentRepository.existsByEmail(email)) {

            throw new DeliveryAgentAlreadyExistsException(
                    "Email is already registered");
        }

        if (deliveryAgentRepository.existsByContact(contact)) {

            throw new DeliveryAgentAlreadyExistsException(
                    "Contact number is already registered");
        }

        if (deliveryAgentRepository.existsByVehicleNumber(vehicleNumber)) {

            throw new DeliveryAgentAlreadyExistsException(
                    "Vehicle number is already registered");
        }

        if (deliveryAgentRepository.existsByLicenseNumber(licenseNumber)) {

            throw new DeliveryAgentAlreadyExistsException(
                    "License number is already registered");
        }
    }


    // Helper 12 - Validate Email During Update

    private void validateEmailForUpdate(String email, Long id) {

        if (deliveryAgentRepository.existsByEmailAndIdNot(email, id)) {

            throw new DeliveryAgentAlreadyExistsException(
                    "Email already exists: " + email);
        }
    }


    // Helper 13 - Validate Contact During Update

    private void validateContactForUpdate(String contact, Long id) {

        if (deliveryAgentRepository.existsByContactAndIdNot(contact, id)) {

            throw new DeliveryAgentAlreadyExistsException(
                    "Contact already exists: " + contact);
        }
    }


    // Helper 14 - Validate Vehicle Number During Update

    private void validateVehicleNumberForUpdate(
            String vehicleNumber, Long id) {

        if (deliveryAgentRepository.existsByVehicleNumberAndIdNot(
                vehicleNumber, id)) {

            throw new DeliveryAgentAlreadyExistsException(
                    "Vehicle number already exists: " + vehicleNumber);
        }
    }


    // Helper 15 - Validate License Number During Update

    private void validateLicenseNumberForUpdate(
            String licenseNumber, Long id) {

        if (deliveryAgentRepository.existsByLicenseNumberAndIdNot(
                licenseNumber, id)) {

            throw new DeliveryAgentAlreadyExistsException(
                    "License number already exists: " + licenseNumber);
        }
    }


    // Helper 16 - Validate PATCH Request

    private void validatePatchRequest(
            DeliveryAgentUpdateRequest request) {

        if (request == null
                || (request.getName() == null
                && request.getEmail() == null
                && request.getContact() == null
                && request.getVehicleNumber() == null
                && request.getVehicleType() == null
                && request.getLicenseNumber() == null)) {

            throw new InvalidDeliveryAgentUpdateException(
                    "At least one field must be provided for update");
        }
    }


    // Helper 17 - Validate Rating

    private void validateRating(Double rating) {

        if (rating == null
                || !Double.isFinite(rating)
                || rating < 0.0
                || rating > 5.0) {

            throw new InvalidRatingException(
                    "Rating must be between 0.0 and 5.0");
        }
    }


    // Helper 18 - Resolve Sorting Direction

    private Sort.Direction resolveSortDirection(String direction) {

        if (direction != null) {

            String normalizedDirection =
                    direction.trim().toLowerCase(Locale.ROOT);

            if ("asc".equals(normalizedDirection)) {
                return Sort.Direction.ASC;
            }

            if ("desc".equals(normalizedDirection)) {
                return Sort.Direction.DESC;
            }
        }

        throw new InvalidSortDirectionException(
                "Invalid sort direction. Allowed values are 'asc' and 'desc'.");
    }


    // Helper 19 - Check Ongoing Shipment Assignment

    private boolean hasOngoingShipments(Long deliveryAgentId) {

        return shipmentRepository
                .existsByDeliveryAgent_IdAndStatusNotIn(
                        deliveryAgentId,
                        TERMINAL_STATUSES);
    }


    // Helper 20 - Validate Delivery Agent Availability

    private void validateDeliveryAgentAvailability(
            DeliveryAgent agent,
            boolean requestedAvailability) {

        // Marking an agent unavailable is allowed
        if (!requestedAvailability) {
            return;
        }

        if (!agent.isActive()) {

            throw new DeliveryAgentConflictException(
                    "Inactive delivery agent cannot be marked as available");
        }

        if (hasOngoingShipments(agent.getId())) {

            throw new DeliveryAgentConflictException(
                    "Delivery agent cannot be marked as available "
                            + "because ongoing shipments are assigned");
        }
    }


    // Helper 21 - Validate Delivery Agent Deactivation

    private void validateDeliveryAgentDeactivation(
            DeliveryAgent agent) {

        if (hasOngoingShipments(agent.getId())) {

            throw new DeliveryAgentConflictException(
                    "Delivery agent cannot be deactivated "
                            + "because ongoing shipments are assigned");
        }
    }
	    
	 // =====================================================
	 // SECURED DELIVERY AGENT PROFILE OPERATIONS
	 // =====================================================
	
	 // 1. Authorized Delivery Agent Retrieval
	
	 @Transactional(readOnly = true)
	 public ResponseStructure<DeliveryAgentResponse>
	         getAuthorizedDeliveryAgentById(
	                 Long id,
	                 AccountPrincipal principal) {
	
	     AccessMode mode = businessProfileSecurityService
	             .authorizeDeliveryAgent(id, principal);
	
	     if (mode == AccessMode.STAFF) {
	
	         return getDeliveryAgentById(id);
	     }
	
	     DeliveryAgent agent = findAgentById(id);
	
	     if (!agent.isActive()) {
	
	         throw new BadCredentialsException(
	                 "Authentication failed");
	     }
	
	     return buildResponse(
	             HttpStatus.OK,
	             "Delivery agent retrieved successfully",
	             convertToResponse(agent));
	 }
	
	
	 // 2. Authorized Delivery Agent Profile Update
	
	 @Transactional(isolation = Isolation.READ_COMMITTED)
	 public ResponseStructure<DeliveryAgentResponse>
	         patchAuthorizedDeliveryAgent(
	                 Long id,
	                 DeliveryAgentUpdateRequest request,
	                 AccountPrincipal principal) {
	
	     AccessMode mode = businessProfileSecurityService
	             .authorizeDeliveryAgent(id, principal);
	
	     if (request == null) {
	
	         throw new InvalidDeliveryAgentUpdateException(
	                 "Update request is required");
	     }
	
	     // Staff retain administrative update permissions.
	
	     if (mode == AccessMode.STAFF) {
	
	         return patchDeliveryAgent(id, request);
	     }
	
	     // Reject restricted fields for self-service updates.
	
	     if (request.getEmail() != null
	             || request.getVehicleNumber() != null
	             || request.getVehicleType() != null
	             || request.getLicenseNumber() != null) {
	
	         throw new AccessDeniedException("Access denied");
	     }
	
	     DeliveryAgentSelfUpdateRequest selfRequest =
	             new DeliveryAgentSelfUpdateRequest(
	                     request.getName(),
	                     request.getContact());
	
	     return updateOwnDeliveryAgent(
	             id, selfRequest, principal);
	 }
	
	
	 // 3. Restricted Self-Service Mutation
	
	 private ResponseStructure<DeliveryAgentResponse>
	         updateOwnDeliveryAgent(
	                 Long id,
	                 DeliveryAgentSelfUpdateRequest request,
	                 AccountPrincipal principal) {
	
	     if (request.name() == null
	             && request.contact() == null) {
	
	         throw new InvalidDeliveryAgentUpdateException(
	                 "At least one allowed field must be provided");
	     }
	
	     businessProfileSecurityService
	             .lockAccountManagement();
	
	     DeliveryAgent agent = lockAgentForUpdate(id);
	
	     businessProfileSecurityService
	             .validateLockedSelfAccount(principal);
	
	     if (!agent.isActive()) {
	
	         throw new BadCredentialsException(
	                 "Authentication failed");
	     }
	
	     // Update name.
	
	     if (request.name() != null) {
	
	         String name = validateAndTrim(
	                 request.name(), "Name");
	
	         if (name.length() > 100) {
	
	             throw new InvalidDeliveryAgentUpdateException(
	                     "Name cannot exceed 100 characters");
	         }
	
	         agent.setName(name);
	     }
	
	     // Update contact.
	
	     if (request.contact() != null) {
	
	         String contact = validateAndTrim(
	                 request.contact(), "Contact");
	
	         if (!contact.matches("^[0-9]{10}$")) {
	
	             throw new InvalidDeliveryAgentUpdateException(
	                     "Contact must contain exactly 10 digits");
	         }
	
	         validateContactForUpdate(contact, id);
	
	         agent.setContact(contact);
	     }
	
	     return saveAndBuildAgentResponse(
	             agent,
	             "Delivery agent updated successfully");
	 }
	
	
	 // 4. Authorized Delivery Agent Availability Update
	
	 @Transactional(isolation = Isolation.READ_COMMITTED)
	 public ResponseStructure<DeliveryAgentResponse>
	         updateAuthorizedAvailability(
	                 Long id,
	                 DeliveryAgentAvailabilityRequest request,
	                 AccountPrincipal principal) {
	
	     AccessMode mode = businessProfileSecurityService
	             .authorizeDeliveryAgent(id, principal);
	
	     if (request == null
	             || request.getAvailabilityStatus() == null) {
	
	         throw new InvalidDeliveryAgentUpdateException(
	                 "Availability status is required");
	     }
	
	     // Preserve staff availability operations.
	
	     if (mode == AccessMode.STAFF) {
	
	         return updateAvailability(id, request);
	     }
	
	     businessProfileSecurityService
	             .lockAccountManagement();
	
	     DeliveryAgent agent = lockAgentForUpdate(id);
	
	     businessProfileSecurityService
	             .validateLockedSelfAccount(principal);
	
	     if (!agent.isActive()) {
	
	         throw new BadCredentialsException(
	                 "Authentication failed");
	     }
	
	     boolean requestedAvailability =
	             request.getAvailabilityStatus();
	
	     // Preserve existing availability business rules.
	
	     validateDeliveryAgentAvailability(
	             agent, requestedAvailability);
	
	     agent.setAvailabilityStatus(requestedAvailability);
	
	     return saveAndBuildAgentResponse(
	             agent,
	             "Delivery agent availability updated successfully");
	 }
}
