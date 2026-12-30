package com.courier.logistics.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.courier.logistics.entity.TrackingHistory;

@Repository
public interface TrackingHistoryRepository
        extends JpaRepository<TrackingHistory, Long> {

    // API 1 - Get All Tracking History Records

    @EntityGraph(attributePaths = "shipment")
    List<TrackingHistory>
        findAllByOrderByEventTimestampAscIdAsc();


    // API 2 - Get Tracking History by ID

    @Override
    @EntityGraph(attributePaths = "shipment")
    Optional<TrackingHistory> findById(Long id);
    
    // API 3 - Get Tracking History by Shipment ID

    @EntityGraph(attributePaths = "shipment")
    List<TrackingHistory>
        findByShipment_IdOrderByEventTimestampAscIdAsc(
                Long shipmentId);


    // API 4 - Get Tracking History by Tracking Number

    @EntityGraph(attributePaths = "shipment")
    List<TrackingHistory>
        findByShipment_TrackingNoOrderByEventTimestampAscIdAsc(
                String trackingNo);
    
    // API 5 - Tracking History Pagination and Sorting

    @Override
    @EntityGraph(attributePaths = "shipment")
    Page<TrackingHistory> findAll(Pageable pageable);

}