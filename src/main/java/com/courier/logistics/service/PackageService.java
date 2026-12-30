package com.courier.logistics.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.dto.PackageResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.entity.PackageEntity;
import com.courier.logistics.enums.PackageType;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.exception.PackageNotFoundException;
import com.courier.logistics.exception.InvalidPackageRequestException;
import com.courier.logistics.exception.ShipmentNotFoundException;
import com.courier.logistics.repository.PackageRepository;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.ShipmentAccessPolicy;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PackageService {

    private final PackageRepository packageRepository;
    private final ShipmentAccessPolicy shipmentAccessPolicy;


    // API 1 - Get All Packages

    @Transactional(readOnly = true)
    public ResponseStructure<List<PackageResponse>> getAllPackages() {

        List<PackageEntity> packages =
                packageRepository.findAllByOrderByIdAsc();

        return buildPackageListResponse(
                packages,
                "All packages fetched successfully",
                "No package records found");
    }


    // API 2 - Get Package By ID

    @Transactional(readOnly = true)
    public ResponseStructure<PackageResponse> getPackageById(
            Long id) {

        validateId(id, "Package ID");

        PackageEntity packageEntity = packageRepository
                .findById(id)
                .orElseThrow(() -> new PackageNotFoundException(
                        "Package not found with ID: " + id));

        return buildResponse(
                HttpStatus.OK,
                "Package fetched successfully",
                convertToResponse(packageEntity));
    }


    // API 3 - Get Package By Shipment ID

    @Transactional(readOnly = true)
    public ResponseStructure<PackageResponse> getPackageByShipmentId(
            Long shipmentId) {

        validateId(shipmentId, "Shipment ID");

        PackageEntity packageEntity = packageRepository
                .findByShipment_Id(shipmentId)
                .orElseThrow(() -> new PackageNotFoundException(
                        "Package not found for shipment ID: "
                                + shipmentId));

        return buildResponse(
                HttpStatus.OK,
                "Package fetched successfully by shipment ID",
                convertToResponse(packageEntity));
    }


    // API 4 - Get Packages By Type

    @Transactional(readOnly = true)
    public ResponseStructure<List<PackageResponse>>
            getPackagesByType(PackageType packageType) {

        if (packageType == null) {

            throw new InvalidPackageRequestException(
                    "Package type is required");
        }

        List<PackageEntity> packages =
                packageRepository
                        .findByPackageTypeOrderByIdAsc(packageType);

        return buildPackageListResponse(
                packages,
                "Packages fetched successfully by type",
                "No packages found with type: " + packageType);
    }


    // API 5 - Get Packages By Fragile Status

    @Transactional(readOnly = true)
    public ResponseStructure<List<PackageResponse>>
            getPackagesByFragileStatus(Boolean fragile) {

        if (fragile == null) {

            throw new InvalidPackageRequestException(
                    "Fragile status is required");
        }

        List<PackageEntity> packages =
                packageRepository
                        .findByFragileOrderByIdAsc(fragile);

        return buildPackageListResponse(
                packages,
                "Packages fetched successfully by fragile status",
                "No packages found with fragile status: "
                        + fragile);
    }


    // ==============================================
    // PACKAGE AUTHORIZATION
    // ==============================================

    // 1. Get Authorized Package By ID

    @Transactional(readOnly = true)
    public ResponseStructure<PackageResponse>
            getAuthorizedPackageById(
                    Long id,
                    AccountPrincipal principal) {

        shipmentAccessPolicy.requireBusinessRole(principal);

        if (shipmentAccessPolicy.isStaff(principal)) {

            return getPackageById(id);
        }

        validateId(id, "Package ID");

        PackageEntity packageEntity = packageRepository
                .findById(id)
                .orElseThrow(() -> new PackageNotFoundException(
                        "Package not found"));

        return buildResponse(
                HttpStatus.OK,
                "Package fetched successfully",
                convertToAuthorizedResponse(
                        packageEntity, principal));
    }


    // 2. Get Authorized Package By Shipment ID

    @Transactional(readOnly = true)
    public ResponseStructure<PackageResponse>
            getAuthorizedPackageByShipmentId(
                    Long shipmentId,
                    AccountPrincipal principal) {

        shipmentAccessPolicy.requireBusinessRole(principal);

        if (shipmentAccessPolicy.isStaff(principal)) {

            return getPackageByShipmentId(shipmentId);
        }

        validateId(shipmentId, "Shipment ID");

        PackageEntity packageEntity = packageRepository
                .findByShipment_Id(shipmentId)
                .orElseThrow(() -> new PackageNotFoundException(
                        "Package not found"));

        return buildResponse(
                HttpStatus.OK,
                "Package fetched successfully by shipment ID",
                convertToAuthorizedResponse(
                        packageEntity, principal));
    }


    // 3. Validate Ownership and Apply Response Privacy

    private PackageResponse convertToAuthorizedResponse(
            PackageEntity packageEntity,
            AccountPrincipal principal) {

        try {

            shipmentAccessPolicy.requireShipmentAccess(
                    packageEntity.getShipment(),
                    principal);

        } catch (ShipmentNotFoundException ex) {

            throw new PackageNotFoundException(
                    "Package not found");
        }

        PackageResponse response =
                convertToResponse(packageEntity);

        if (principal.getRole() == UserRole.DELIVERY_AGENT) {

            response.setDescription(null);
        }

        return response;
    }


    // ==============================================
    // REUSABLE HELPER METHODS
    // ==============================================

    // 1. Convert PackageEntity to PackageResponse

    private PackageResponse convertToResponse(
            PackageEntity packageEntity) {

        PackageResponse response = new PackageResponse();

        response.setId(packageEntity.getId());

        response.setShipmentId(
                packageEntity.getShipment().getId());

        response.setPackageType(
                packageEntity.getPackageType());

        response.setPackageCount(
                packageEntity.getPackageCount());

        response.setFragile(packageEntity.getFragile());

        response.setLength(packageEntity.getLength());

        response.setWidth(packageEntity.getWidth());

        response.setHeight(packageEntity.getHeight());

        response.setDescription(
                packageEntity.getDescription());

        return response;
    }


    // 2. Build Package List Response

    private ResponseStructure<List<PackageResponse>>
            buildPackageListResponse(
                    List<PackageEntity> packages,
                    String successMessage,
                    String notFoundMessage) {

        if (packages.isEmpty()) {

            throw new PackageNotFoundException(
                    notFoundMessage);
        }

        List<PackageResponse> responses = packages
                .stream()
                .map(this::convertToResponse)
                .toList();

        return buildResponse(
                HttpStatus.OK,
                successMessage,
                responses);
    }


    // 3. Build Generic Response

    private <T> ResponseStructure<T> buildResponse(
            HttpStatus status,
            String message,
            T data) {

        ResponseStructure<T> response =
                new ResponseStructure<>();

        response.setStatusCode(status.value());
        response.setMessage(message);
        response.setData(data);

        return response;
    }


    // 4. Validate ID

    private void validateId(Long id, String fieldName) {

        if (id == null || id <= 0) {

            throw new InvalidPackageRequestException(
                    fieldName + " must be positive");
        }
    }
}