package com.courier.logistics.controller;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.courier.logistics.dto.PublicTrackingResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.security.PublicTrackingRateLimiter;
import com.courier.logistics.service.PublicTrackingService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/public/tracking")
@RequiredArgsConstructor
public class PublicTrackingController {

    private final PublicTrackingService publicTrackingService;

    private final PublicTrackingRateLimiter rateLimiter;


    @GetMapping("/{trackingNo}")
    public ResponseEntity<ResponseStructure<PublicTrackingResponse>>
            trackShipment(
                    @PathVariable String trackingNo,
                    HttpServletRequest request) {

        if (!rateLimiter.allowRequest(request.getRemoteAddr())) {

            ResponseStructure<PublicTrackingResponse> response =
                    buildResponse(
                            HttpStatus.TOO_MANY_REQUESTS,
                            "Too many tracking requests",
                            null);

            return ResponseEntity
                    .status(HttpStatus.TOO_MANY_REQUESTS)
                    .header("Retry-After", "60")
                    .header("Cache-Control", "no-store")
                    .body(response);
        }

        Optional<PublicTrackingResponse> tracking =
                publicTrackingService.trackShipment(trackingNo);

        if (tracking.isEmpty()) {

            return ResponseEntity
                    .status(HttpStatus.NOT_FOUND)
                    .header("Cache-Control", "no-store")
                    .body(buildResponse(
                            HttpStatus.NOT_FOUND,
                            "Tracking information not found",
                            null));
        }

        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(buildResponse(
                        HttpStatus.OK,
                        "Tracking information fetched successfully",
                        tracking.get()));
    }


    private ResponseStructure<PublicTrackingResponse> buildResponse(
            HttpStatus status,
            String message,
            PublicTrackingResponse data) {

        ResponseStructure<PublicTrackingResponse> response =
                new ResponseStructure<>();

        response.setStatusCode(status.value());
        response.setMessage(message);
        response.setData(data);

        return response;
    }
}