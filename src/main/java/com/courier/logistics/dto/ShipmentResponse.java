package com.courier.logistics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.courier.logistics.enums.ShipmentStatus;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class ShipmentResponse {

    // 1. Identification

    private Long id;
    private String trackingNo;


    // 2. Shipment Information

    private String source;
    private String destination;
    private BigDecimal weight;


    // 3. Sender Information

    private String senderName;
    private String senderContact;
    private String pickupAddress;
    private String pickupPincode;


    // 4. Receiver Information

    private String receiverName;
    private String receiverContact;
    private String deliveryAddress;
    private String deliveryPincode;


    // 5. Delivery Information

    private LocalDate deliveryDate;
    private ShipmentStatus status;


    // 6. Customer Information

    private Long customerId;
    private String customerName;


    // 7. Delivery Agent Information

    private Long deliveryAgentId;
    private String deliveryAgentName;


    // 8. Warehouse Information

    private Long warehouseId;
    private String warehouseName;
    private String warehouseCode;


    // 9. Child Entity Information

    private PackageResponse packageEntity;
    private PaymentResponse payment;
    private List<TrackingHistoryResponse> trackingHistory;


    // 10. Warehouse Occupancy

    private Boolean warehouseOccupied;


    // 11. Timestamps

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime pickedUpAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime cancelledAt;


    // 12. Additional Information

    private String cancellationReason;
    private String specialInstructions;
}