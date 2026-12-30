package com.courier.logistics.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.courier.logistics.entity.Payment;
import com.courier.logistics.enums.PaymentStatus;

@Repository
public interface PaymentRepository
        extends JpaRepository<Payment, Long> {

    // API 1 - Get All Payments
    List<Payment> findAllByOrderByIdAsc();

    // API 2 - Get Payment By ID
    // Use inherited findById() method
    
    // API 3 - Get Payment By Shipment ID

    Optional<Payment> findByShipment_Id(Long shipmentId);


    // API 4 - Get Payments By Status

    List<Payment> findByPaymentStatusOrderByIdAsc( PaymentStatus paymentStatus);
    
    // API 5 - Pagination and Sorting
    // Uses inherited findAll(Pageable pageable)
    
    // API 6 - Find Shipment ID for Payment Processing

    @Query("""
            SELECT p.shipment.id
            FROM Payment p
            WHERE p.id = :paymentId
            """)
    Optional<Long> findShipmentIdByPaymentId(
            @Param("paymentId") Long paymentId);


}