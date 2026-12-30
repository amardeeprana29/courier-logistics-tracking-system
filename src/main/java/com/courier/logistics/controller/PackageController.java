package com.courier.logistics.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;

import com.courier.logistics.dto.PackageResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.enums.PackageType;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.PackageService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/packages")
@RequiredArgsConstructor
@PreAuthorize("@businessAccessPolicy.isStaff(authentication)")
public class PackageController {

    private final PackageService packageService;


    // API 1 - Get All Packages

    @GetMapping
    public ResponseEntity<ResponseStructure<List<PackageResponse>>>
            getAllPackages() {

        return ResponseEntity.ok(
                packageService.getAllPackages());
    }


    // API 2 - Get Package By ID

    @GetMapping("/{id}")
    @PreAuthorize("@businessAccessPolicy.isBusinessUser(authentication)")
    public ResponseEntity<ResponseStructure<PackageResponse>>
            getPackageById(
                    @PathVariable("id") Long id,
                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return ResponseEntity.ok(
                packageService.getAuthorizedPackageById(
                        id, principal));
    }


    // API 3 - Get Package By Shipment ID

    @GetMapping("/shipment/{shipmentId}")
    @PreAuthorize("@businessAccessPolicy.isBusinessUser(authentication)")
    public ResponseEntity<ResponseStructure<PackageResponse>>
            getPackageByShipmentId(
                    @PathVariable("shipmentId") Long shipmentId,
                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return ResponseEntity.ok(
                packageService.getAuthorizedPackageByShipmentId(
                        shipmentId, principal));
    }


    // API 4 - Get Packages By Type

    @GetMapping("/type/{packageType}")
    public ResponseEntity<ResponseStructure<List<PackageResponse>>>
            getPackagesByType(
                    @PathVariable("packageType")
                    PackageType packageType) {

        return ResponseEntity.ok(
                packageService.getPackagesByType(packageType));
    }


    // API 5 - Get Packages By Fragile Status

    @GetMapping("/fragile/{fragile}")
    public ResponseEntity<ResponseStructure<List<PackageResponse>>>
            getPackagesByFragileStatus(
                    @PathVariable("fragile") Boolean fragile) {

        return ResponseEntity.ok(
                packageService.getPackagesByFragileStatus(fragile));
    }
}