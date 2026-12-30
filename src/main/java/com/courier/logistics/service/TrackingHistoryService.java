package com.courier.logistics.service;

import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.dto.TrackingHistoryResponse;
import com.courier.logistics.entity.TrackingHistory;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.exception.ShipmentNotFoundException;
import com.courier.logistics.exception.InvalidTrackingHistoryRequestException;
import com.courier.logistics.exception.NoTrackingHistoryFoundException;
import com.courier.logistics.repository.TrackingHistoryRepository;

import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.ShipmentAccessPolicy;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TrackingHistoryService {

    private final TrackingHistoryRepository trackingHistoryRepository;
    private final ShipmentAccessPolicy shipmentAccessPolicy;


    // API 1 - Get All Tracking History Records

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            getAllTrackingHistory() {

        List<TrackingHistory> trackingHistoryList =
                trackingHistoryRepository
                    .findAllByOrderByEventTimestampAscIdAsc();

        if (trackingHistoryList.isEmpty()) {

            throw new NoTrackingHistoryFoundException(
                    "No tracking history records found");

        }

        List<TrackingHistoryResponse> responseList =
                trackingHistoryList.stream()
                    .map(this::convertToTrackingHistoryResponse)
                    .toList();

        return buildResponse(
                HttpStatus.OK,
                "Tracking history records fetched successfully",
                responseList);

    }


    // API 2 - Get Tracking History by ID

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<TrackingHistoryResponse>>
            getTrackingHistoryById(Long id) {

        validateId(id);

        TrackingHistory trackingHistory =
                trackingHistoryRepository.findById(id)
                    .orElseThrow(() ->
                        new NoTrackingHistoryFoundException(
                            "Tracking history not found with ID: " + id));

        return buildResponse(
                HttpStatus.OK,
                "Tracking history fetched successfully",
                convertToTrackingHistoryResponse(trackingHistory));

    }
    
 // API 3 - Get Tracking History by Shipment ID

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            getTrackingHistoryByShipmentId(Long shipmentId) {

        validateId(shipmentId);

        List<TrackingHistory> trackingHistoryList =
                trackingHistoryRepository
                    .findByShipment_IdOrderByEventTimestampAscIdAsc(
                            shipmentId);

        if (trackingHistoryList.isEmpty()) {

            throw new NoTrackingHistoryFoundException(
                    "No tracking history found for Shipment ID: "
                            + shipmentId);

        }

        List<TrackingHistoryResponse> responseList =
                trackingHistoryList.stream()
                    .map(this::convertToTrackingHistoryResponse)
                    .toList();

        return buildResponse(
                HttpStatus.OK,
                "Shipment tracking history fetched successfully",
                responseList);

    }
    
 // API 4 - Get Tracking History by Tracking Number

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            getTrackingHistoryByTrackingNo(String trackingNo) {

        String normalizedTrackingNo =
                validateTrackingNo(trackingNo);

        List<TrackingHistory> trackingHistoryList =
                trackingHistoryRepository
                    .findByShipment_TrackingNoOrderByEventTimestampAscIdAsc(
                            normalizedTrackingNo);

        if (trackingHistoryList.isEmpty()) {

            throw new NoTrackingHistoryFoundException(
                    "No tracking history found for tracking number: "
                            + normalizedTrackingNo);

        }

        List<TrackingHistoryResponse> responseList =
                trackingHistoryList.stream()
                    .map(this::convertToTrackingHistoryResponse)
                    .toList();

        return buildResponse(
                HttpStatus.OK,
                "Shipment tracking history fetched successfully",
                responseList);

    }
    
   // API 5 - Tracking History Pagination and Sorting

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<Page<TrackingHistoryResponse>>>
            getTrackingHistoryWithPaginationAndSorting(
                    int page,
                    int size,
                    String sortBy,
                    String direction) {

        // 1. Validate pagination parameters

        validatePaginationParameters(page, size);


        // 2. Validate and resolve sorting field

        String sortProperty = resolveSortProperty(sortBy);


        // 3. Validate sorting direction

        Sort.Direction sortDirection =
                resolveSortDirection(direction);


        // 4. Build deterministic sorting

        Sort sort = Sort.by(sortDirection, sortProperty);

        if (!"id".equals(sortProperty)) {

            sort = sort.and(
                    Sort.by(sortDirection, "id"));

        }


        // 5. Create Pageable

        Pageable pageable =
                PageRequest.of(page, size, sort);


        // 6. Fetch paginated Tracking History

        Page<TrackingHistory> trackingHistoryPage =
                trackingHistoryRepository.findAll(pageable);


        // 7. Validate result

        if (trackingHistoryPage.isEmpty()) {

            throw new NoTrackingHistoryFoundException(
                    "No tracking history records found for page: "
                            + page);

        }


        // 8. Convert Entity Page into DTO Page

        Page<TrackingHistoryResponse> responsePage =
                trackingHistoryPage.map(
                        this::convertToTrackingHistoryResponse);


        // 9. Build response

        return buildResponse(
                HttpStatus.OK,
                "Tracking history records fetched successfully",
                responsePage);

    }


    // ==================================================
    // REUSABLE HELPER METHODS
    // ==================================================


    // Helper 1 - Convert Entity to Response DTO

    private TrackingHistoryResponse convertToTrackingHistoryResponse(
            TrackingHistory trackingHistory) {

        TrackingHistoryResponse response =
                new TrackingHistoryResponse();

        response.setId(trackingHistory.getId());

        response.setShipmentId(
                trackingHistory.getShipment().getId());

        response.setTrackingNo(
                trackingHistory.getShipment().getTrackingNo());

        response.setLocation(trackingHistory.getLocation());

        response.setRemarks(trackingHistory.getRemarks());

        response.setPreviousStatus(
                trackingHistory.getPreviousStatus());

        response.setStatus(trackingHistory.getStatus());

        response.setEventTimestamp(
                trackingHistory.getEventTimestamp());

        return response;

    }


    // Helper 2 - Validate ID

    private void validateId(Long id) {

        if (id == null || id <= 0) {

            throw new InvalidTrackingHistoryRequestException(
                    "ID must be greater than zero");

        }

    }


    // Helper 3 - Build Generic Response

    private <T> ResponseEntity<ResponseStructure<T>> buildResponse(
            HttpStatus status,
            String message,
            T data) {

        ResponseStructure<T> response =
                new ResponseStructure<>();

        response.setStatusCode(status.value());

        response.setMessage(message);

        response.setData(data);

        return ResponseEntity.status(status).body(response);

    }
    
   // Helper 4 - Validate and Normalize Tracking Number

    private String validateTrackingNo(String trackingNo) {

        if (trackingNo == null || trackingNo.isBlank()) {

            throw new InvalidTrackingHistoryRequestException(
                    "Tracking number must not be blank");

        }

        return trackingNo.trim().toUpperCase(Locale.ROOT);

    }
    
    // Helper 5 - Validate Pagination Parameters

    private void validatePaginationParameters(
            int page, int size) {

        if (page < 0) {

            throw new InvalidTrackingHistoryRequestException(
                    "Page number must be greater than or equal to zero");

        }

        if (size < 1 || size > 100) {

            throw new InvalidTrackingHistoryRequestException(
                    "Page size must be between 1 and 100");

        }

    }
    
 // Helper 6 - Validate and Resolve Sorting Property

    private String resolveSortProperty(String sortBy) {

        if (sortBy == null || sortBy.isBlank()) {

            throw new InvalidTrackingHistoryRequestException(
                    "Sorting field must not be blank");

        }

        return switch (sortBy.trim()) {

            case "id" -> "id";

            case "eventTimestamp" -> "eventTimestamp";

            case "location" -> "location";

            case "status" -> "status";

            case "previousStatus" -> "previousStatus";

            case "shipmentId" -> "shipment.id";

            case "trackingNo" -> "shipment.trackingNo";

            default -> throw
                    new InvalidTrackingHistoryRequestException(
                        "Invalid sorting field: " + sortBy);

        };
        
    }
    
    // Helper 7 - Validate Sorting Direction

    private Sort.Direction resolveSortDirection(
            String direction) {

        if (direction == null || direction.isBlank()) {

            throw new InvalidTrackingHistoryRequestException(
                    "Sorting direction must not be blank");

        }

        return switch (
                direction.trim().toLowerCase(Locale.ROOT)) {

            case "asc" -> Sort.Direction.ASC;

            case "desc" -> Sort.Direction.DESC;

            default -> throw
                    new InvalidTrackingHistoryRequestException(
                        "Sorting direction must be asc or desc");

        };

    }
    


    // ==================================================
    // Tracking history authorization
    // ==================================================

    // 1. Get authorized tracking history by event ID

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<TrackingHistoryResponse>>
            getAuthorizedTrackingHistoryById(
                    Long id,
                    AccountPrincipal principal) {

        shipmentAccessPolicy.requireBusinessRole(principal);

        if (shipmentAccessPolicy.isStaff(principal)) {

            return getTrackingHistoryById(id);
        }

        validateId(id);

        TrackingHistory history = trackingHistoryRepository
                .findById(id)
                .orElseThrow(() -> new NoTrackingHistoryFoundException(
                        "Tracking history not found"));

        return buildResponse(
                HttpStatus.OK,
                "Tracking history fetched successfully",
                convertToAuthorizedResponse(history, principal));
    }


    // 2. Get authorized tracking history by shipment ID

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            getAuthorizedTrackingHistoryByShipmentId(
                    Long shipmentId,
                    AccountPrincipal principal) {

        shipmentAccessPolicy.requireBusinessRole(principal);

        if (shipmentAccessPolicy.isStaff(principal)) {

            return getTrackingHistoryByShipmentId(shipmentId);
        }

        validateId(shipmentId);

        List<TrackingHistory> histories = trackingHistoryRepository
                .findByShipment_IdOrderByEventTimestampAscIdAsc(shipmentId);

        return buildAuthorizedHistoryList(histories, principal);
    }


    // 3. Get authorized tracking history by tracking number

    @Transactional(readOnly = true)
    public ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            getAuthorizedTrackingHistoryByTrackingNo(
                    String trackingNo,
                    AccountPrincipal principal) {

        shipmentAccessPolicy.requireBusinessRole(principal);

        if (shipmentAccessPolicy.isStaff(principal)) {

            return getTrackingHistoryByTrackingNo(trackingNo);
        }

        String normalizedTrackingNo = validateTrackingNo(trackingNo);

        List<TrackingHistory> histories = trackingHistoryRepository
                .findByShipment_TrackingNoOrderByEventTimestampAscIdAsc(
                        normalizedTrackingNo);

        return buildAuthorizedHistoryList(histories, principal);
    }


    // 4. Validate all records before returning the response list.

    private ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            buildAuthorizedHistoryList(
                    List<TrackingHistory> histories,
                    AccountPrincipal principal) {

        if (histories.isEmpty()) {

            throw new NoTrackingHistoryFoundException(
                    "Tracking history not found");
        }

        List<TrackingHistoryResponse> responses = histories.stream()
                .map(history -> convertToAuthorizedResponse(history, principal))
                .toList();

        return buildResponse(
                HttpStatus.OK,
                "Shipment tracking history fetched successfully",
                responses);
    }


    // 5. Apply shipment ownership and delivery-agent response privacy.

    private TrackingHistoryResponse convertToAuthorizedResponse(
            TrackingHistory history,
            AccountPrincipal principal) {

        try {

            shipmentAccessPolicy.requireShipmentAccess(
                    history.getShipment(), principal);

        } catch (ShipmentNotFoundException ex) {

            throw new NoTrackingHistoryFoundException(
                    "Tracking history not found");
        }

        TrackingHistoryResponse response =
                convertToTrackingHistoryResponse(history);

        // The unstructured location and remarks may contain personal data.
        // Agents receive event status, timestamps and shipment identification.
        if (principal.getRole() == UserRole.DELIVERY_AGENT) {

            response.setLocation(null);
            response.setRemarks(null);
        }

        return response;
    }
}
