package com.courier.logistics.dto;

import java.time.LocalDateTime;

import com.courier.logistics.enums.ShipmentStatus;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class TrackingHistoryResponse {

    private Long id;
    private Long shipmentId;
    private String trackingNo;
    private String location;
    private String remarks;
    private ShipmentStatus previousStatus;
    private ShipmentStatus status;
    private LocalDateTime eventTimestamp;
}