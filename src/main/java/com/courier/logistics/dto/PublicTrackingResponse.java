package com.courier.logistics.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.courier.logistics.enums.ShipmentStatus;

public record PublicTrackingResponse(

        String trackingNo,
        ShipmentStatus status,
        LocalDate estimatedDeliveryDate,
        List<Milestone> milestones,
        LocalDateTime lastUpdatedAt

) {

    public record Milestone(

            ShipmentStatus status,
            LocalDateTime eventTimestamp

    ) {}
}