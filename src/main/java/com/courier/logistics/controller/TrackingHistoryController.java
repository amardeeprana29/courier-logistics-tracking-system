package com.courier.logistics.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.dto.TrackingHistoryResponse;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.TrackingHistoryService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/tracking-history")
@RequiredArgsConstructor
@PreAuthorize("@businessAccessPolicy.isStaff(authentication)")
public class TrackingHistoryController {

    private final TrackingHistoryService trackingHistoryService;


    // API 1 - Get All Tracking History Records

    @GetMapping
    public ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            getAllTrackingHistory() {

        return trackingHistoryService.getAllTrackingHistory();
    }


    // API 2 - Get Tracking History by ID

    @GetMapping("/{id}")
    @PreAuthorize("@businessAccessPolicy.isBusinessUser(authentication)")
    public ResponseEntity<ResponseStructure<TrackingHistoryResponse>>
            getTrackingHistoryById(
                    @PathVariable Long id,
                    @AuthenticationPrincipal AccountPrincipal principal) {

        return trackingHistoryService.getAuthorizedTrackingHistoryById(
                id, principal);
    }


    // API 3 - Get Tracking History by Shipment ID

    @GetMapping("/shipment/{shipmentId}")
    @PreAuthorize("@businessAccessPolicy.isBusinessUser(authentication)")
    public ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            getTrackingHistoryByShipmentId(
                    @PathVariable Long shipmentId,
                    @AuthenticationPrincipal AccountPrincipal principal) {

        return trackingHistoryService
                .getAuthorizedTrackingHistoryByShipmentId(
                        shipmentId, principal);
    }


    // API 4 - Get Tracking History by Tracking Number

    @GetMapping("/tracking-number/{trackingNo}")
    @PreAuthorize("@businessAccessPolicy.isBusinessUser(authentication)")
    public ResponseEntity<ResponseStructure<List<TrackingHistoryResponse>>>
            getTrackingHistoryByTrackingNo(
                    @PathVariable String trackingNo,
                    @AuthenticationPrincipal AccountPrincipal principal) {

        return trackingHistoryService
                .getAuthorizedTrackingHistoryByTrackingNo(
                        trackingNo, principal);
    }


    // API 5 - Tracking History Pagination and Sorting

    @GetMapping("/page")
    public ResponseEntity<ResponseStructure<Page<TrackingHistoryResponse>>>
            getTrackingHistoryWithPaginationAndSorting(
                    @RequestParam(defaultValue = "0") int page,
                    @RequestParam(defaultValue = "10") int size,
                    @RequestParam(defaultValue = "eventTimestamp") String sortBy,
                    @RequestParam(defaultValue = "desc") String direction) {

        return trackingHistoryService
                .getTrackingHistoryWithPaginationAndSorting(
                        page, size, sortBy, direction);
    }
}
