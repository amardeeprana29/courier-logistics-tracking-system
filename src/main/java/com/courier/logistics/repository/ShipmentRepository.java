package com.courier.logistics.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.courier.logistics.entity.Shipment;
import com.courier.logistics.enums.ShipmentStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface ShipmentRepository
        extends JpaRepository<Shipment, Long> {

    // 1. Check tracking number uniqueness

    boolean existsByTrackingNo(String trackingNo);


    // 2. Check ongoing shipments of a customer

    boolean existsByCustomer_IdAndStatusNotIn(
            Long customerId,
            Collection<ShipmentStatus> statuses);


    // 3. Check ongoing shipments of a delivery agent

    boolean existsByDeliveryAgent_IdAndStatusNotIn(
            Long deliveryAgentId,
            Collection<ShipmentStatus> statuses);


    // 4. Check warehouse shipment association

    boolean existsByWarehouse_Id(Long warehouseId);
    
	 // API 4 - Find Shipment By Tracking Number
	
	    Optional<Shipment> findByTrackingNo(String trackingNo);
    
	 // API 5 - Get Shipments By Customer ID
	    List<Shipment> findByCustomer_IdOrderByIdAsc(Long customerId);
	
	    // API 6 - Get Shipments By Warehouse ID
	    List<Shipment> findByWarehouse_IdOrderByIdAsc(Long warehouseId);
	
	    // API 7 - Get Shipments By Delivery Agent ID
	    List<Shipment> findByDeliveryAgent_IdOrderByIdAsc(Long agentId);
	    
	 // API 8 - Get Shipments By Route
	    List<Shipment> findBySourceIgnoreCaseAndDestinationIgnoreCaseOrderByIdAsc(
	            String source, String destination);

	    // API 9 - Get Shipments By Delivery Date
	    List<Shipment> findByDeliveryDateOrderByIdAsc(
	            LocalDate deliveryDate);

	    // API 10 - Get Shipments By Status
	    List<Shipment> findByStatusOrderByIdAsc(
	            ShipmentStatus status);
	    
	 // Find and lock shipment for transactional updates
	    @Lock(LockModeType.PESSIMISTIC_WRITE)
	    @Query("SELECT s FROM Shipment s WHERE s.id = :id")
	    Optional<Shipment> findByIdForUpdate(@Param("id") Long id);
    
}