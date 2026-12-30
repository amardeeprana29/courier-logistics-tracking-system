package com.courier.logistics.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.courier.logistics.entity.PackageEntity;
import com.courier.logistics.enums.PackageType;

@Repository
public interface PackageRepository
        extends JpaRepository<PackageEntity, Long> {

    // API 1 - Get All Packages

    List<PackageEntity> findAllByOrderByIdAsc();


    // API 2 - Get Package By ID
    // Uses inherited findById()


    // API 3 - Get Package By Shipment ID

    Optional<PackageEntity> findByShipment_Id(
            Long shipmentId);


    // API 4 - Get Packages By Type

    List<PackageEntity> findByPackageTypeOrderByIdAsc(
            PackageType packageType);


    // API 5 - Get Packages By Fragile Status

    List<PackageEntity> findByFragileOrderByIdAsc(
            Boolean fragile);

}