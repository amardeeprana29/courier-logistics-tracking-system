package com.courier.logistics.controller;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.dto.ShipmentAgentUpdateRequest;
import com.courier.logistics.dto.ShipmentCancellationRequest;
import com.courier.logistics.dto.ShipmentDestinationUpdateRequest;
import com.courier.logistics.dto.ShipmentDetailsUpdateRequest;
import com.courier.logistics.dto.ShipmentRequest;
import com.courier.logistics.dto.ShipmentResponse;
import com.courier.logistics.dto.ShipmentStatusUpdateRequest;
import com.courier.logistics.dto.ShipmentWarehouseUpdateRequest;
import com.courier.logistics.service.ShipmentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.courier.logistics.security.AccountPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/shipments")
@RequiredArgsConstructor
@PreAuthorize("@businessAccessPolicy.isStaff(authentication)")
public class ShipmentController {
    private final ShipmentService shipmentService;

    // API 1 - Create Shipment
    @PostMapping
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            createShipment(
                    @Valid @RequestBody ShipmentRequest request) {
        return shipmentService.createShipment(request);
    }

    // API 2 - Get All Shipments
    @GetMapping
    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
            getAllShipments() {
        return shipmentService.getAllShipments();
    }

    // API 3 - Get Shipment By ID
    @GetMapping("/{id}")
    @PreAuthorize("@businessAccessPolicy.isBusinessUser(authentication)")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            getShipmentById(
                    @PathVariable Long id,
                    @AuthenticationPrincipal AccountPrincipal principal) {
        return shipmentService.getAuthorizedShipmentById(
                id, principal);
    }

    // API 4 - Get Shipment By Tracking Number
    @GetMapping("/tracking/{trackingNo}")
    @PreAuthorize("@businessAccessPolicy.isBusinessUser(authentication)")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            getShipmentByTrackingNo(
                    @PathVariable String trackingNo,
                    @AuthenticationPrincipal AccountPrincipal principal) {
        return shipmentService.getAuthorizedShipmentByTrackingNo(
                trackingNo, principal);
    }

    // API 5 - Get Shipments By Customer ID
    @GetMapping("/customer/{customerId}")
    @PreAuthorize("@businessAccessPolicy.isStaffOrCustomer(authentication)")
    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
            getShipmentsByCustomerId(
                    @PathVariable Long customerId,
                    @AuthenticationPrincipal AccountPrincipal principal) {
        return shipmentService.getAuthorizedShipmentsByCustomerId(
                customerId, principal);
    }

    // API 6 - Get Shipments By Warehouse ID
    @GetMapping("/warehouse/{warehouseId}")
    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
            getShipmentsByWarehouseId(@PathVariable Long warehouseId) {
        return shipmentService.getShipmentsByWarehouseId(warehouseId);
    }

    // API 7 - Get Shipments By Delivery Agent ID
    @GetMapping("/agent/{agentId}")
    @PreAuthorize("@businessAccessPolicy.isStaffOrDeliveryAgent(authentication)")
    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
            getShipmentsByDeliveryAgentId(
                    @PathVariable Long agentId,
                    @AuthenticationPrincipal AccountPrincipal principal) {
        return shipmentService.getAuthorizedShipmentsByDeliveryAgentId(
                agentId, principal);
    }

    // API 8 - Get Shipments By Route
    @GetMapping("/route")
    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
            getShipmentsByRoute(
                    @RequestParam("source") String source,
                    @RequestParam("destination") String destination) {
        return shipmentService.getShipmentsByRoute(
                source, destination);
    }

    // API 9 - Get Shipments By Delivery Date
    @GetMapping("/delivery-date")
    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
            getShipmentsByDeliveryDate(
                    @RequestParam("deliveryDate")
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate deliveryDate) {
        return shipmentService.getShipmentsByDeliveryDate(
                deliveryDate);
    }

    // API 10 - Get Shipments By Status
    @GetMapping("/status/{status}")
    public ResponseEntity<ResponseStructure<List<ShipmentResponse>>>
            getShipmentsByStatus(@PathVariable String status) {
        return shipmentService.getShipmentsByStatus(status);
    }

    // API 11 - Shipment Pagination and Sorting
    @GetMapping("/pagination")
    public ResponseEntity<ResponseStructure<Page<ShipmentResponse>>>
            getShipmentsWithPaginationAndSorting(
                    @RequestParam(defaultValue = "0")
                    int page,
                    @RequestParam(defaultValue = "5")
                    int size,
                    @RequestParam(defaultValue = "id")
                    String sortBy,
                    @RequestParam(defaultValue = "ASC")
                    String sortDirection) {
        return shipmentService
                .getShipmentsWithPaginationAndSorting(
                        page, size, sortBy, sortDirection);
    }

    // API 12 - Update Shipment Status
    @PatchMapping("/{id}/status")
    @PreAuthorize("@businessAccessPolicy.isStaffOrDeliveryAgent(authentication)")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            updateShipmentStatus(
                    @PathVariable Long id,
                    @Valid @RequestBody ShipmentStatusUpdateRequest request,
                    @AuthenticationPrincipal AccountPrincipal principal) {
        return shipmentService.updateAuthorizedShipmentStatus(
                id, request, principal);
    }

    // API 13 - Reassign Delivery Agent
    @PatchMapping("/{id}/agent")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            reassignDeliveryAgent(
                    @PathVariable Long id,
                    @Valid @RequestBody
                    ShipmentAgentUpdateRequest request) {
        return shipmentService.reassignDeliveryAgent(id, request);
    }

    // API 14 - Reassign Warehouse
    @PatchMapping("/{id}/warehouse")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            reassignWarehouse(
                    @PathVariable Long id,
                    @Valid @RequestBody
                    ShipmentWarehouseUpdateRequest request) {
        return shipmentService.reassignWarehouse(id, request);
    }

    // API 15 - Update Shipment Destination
    @PatchMapping("/{id}/destination")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            updateShipmentDestination(
                    @PathVariable Long id,
                    @Valid @RequestBody
                    ShipmentDestinationUpdateRequest request) {
        return shipmentService.updateShipmentDestination(id, request);
    }

    // API 16 - Update Shipment Details
    @PatchMapping("/{id}/details")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            updateShipmentDetails(
                    @PathVariable Long id,
                    @Valid @RequestBody
                    ShipmentDetailsUpdateRequest request) {
        return shipmentService.updateShipmentDetails(id, request);
    }

    // API 17 - Cancel Shipment
    @PatchMapping("/{id}/cancel")
    @PreAuthorize("@businessAccessPolicy.isStaffOrCustomer(authentication)")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            cancelShipment(
                    @PathVariable Long id,
                    @Valid @RequestBody ShipmentCancellationRequest request,
                    @AuthenticationPrincipal AccountPrincipal principal) {
        return shipmentService.cancelAuthorizedShipment(
                id, request, principal);
    }

    // API 18 - Logical Delete Shipment
    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseStructure<ShipmentResponse>>
            deleteShipment(
                    @PathVariable Long id,
                    @RequestParam("reason") String reason,
                    @RequestParam("location") String location) {
        return shipmentService.deleteShipment(
                id,
                reason,
                location);
    }
}
