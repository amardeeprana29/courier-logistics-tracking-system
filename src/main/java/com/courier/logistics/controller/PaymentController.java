package com.courier.logistics.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.courier.logistics.dto.PaymentProcessRequest;
import com.courier.logistics.dto.PaymentResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.enums.PaymentStatus;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.PaymentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@PreAuthorize("@businessAccessPolicy.isStaff(authentication)")
public class PaymentController {

    private final PaymentService paymentService;


    // API 1 - Get All Payments

    @GetMapping
    public ResponseEntity<ResponseStructure<List<PaymentResponse>>>
            getAllPayments() {

        return paymentService.getAllPayments();
    }


    // API 2 - Get Payment By ID

    @GetMapping("/{id}")
    @PreAuthorize("@businessAccessPolicy.isStaffOrCustomer(authentication)")
    public ResponseEntity<ResponseStructure<PaymentResponse>>
            getPaymentById(
                    @PathVariable Long id,
                    @AuthenticationPrincipal AccountPrincipal principal) {

        return paymentService.getAuthorizedPaymentById(id, principal);
    }


    // API 3 - Get Payment By Shipment ID

    @GetMapping("/shipment/{shipmentId}")
    @PreAuthorize("@businessAccessPolicy.isStaffOrCustomer(authentication)")
    public ResponseEntity<ResponseStructure<PaymentResponse>>
            getPaymentByShipmentId(
                    @PathVariable Long shipmentId,
                    @AuthenticationPrincipal AccountPrincipal principal) {

        return paymentService.getAuthorizedPaymentByShipmentId(
                shipmentId, principal);
    }


    // API 4 - Get Payments By Status

    @GetMapping("/status/{paymentStatus}")
    public ResponseEntity<ResponseStructure<List<PaymentResponse>>>
            getPaymentsByStatus(
                    @PathVariable PaymentStatus paymentStatus) {

        return paymentService.getPaymentsByStatus(paymentStatus);
    }


    // API 5 - Payment Pagination and Sorting

    @GetMapping("/page")
    public ResponseEntity<ResponseStructure<Page<PaymentResponse>>>
            getPaymentsWithPagination(
                    @RequestParam(defaultValue = "0") int page,
                    @RequestParam(defaultValue = "10") int size,
                    @RequestParam(defaultValue = "id") String sortBy,
                    @RequestParam(defaultValue = "asc") String direction) {

        return paymentService.getPaymentsWithPagination(
                page, size, sortBy, direction);
    }


    // API 6 - Simulated Payment Processing and Retry

    @PatchMapping("/{id}/process")
    @PreAuthorize("@businessAccessPolicy.isStaffOrCustomer(authentication)")
    public ResponseEntity<ResponseStructure<PaymentResponse>>
            processPayment(
                    @PathVariable Long id,
                    @Valid @RequestBody PaymentProcessRequest request,
                    @AuthenticationPrincipal AccountPrincipal principal) {

        return paymentService.processAuthorizedPayment(
                id, request, principal);
    }
}
