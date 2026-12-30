package com.courier.logistics.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import com.courier.logistics.enums.ShipmentStatus;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tracking_history")
@Getter
@Setter
@NoArgsConstructor
public class TrackingHistory {

    // 1. Identification

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // 2. Tracking Information

    @NotBlank(message = "Location is required")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String location;

    @NotBlank(message = "Remarks are required")
    @Size(max = 500)
    @Column(nullable = false, length = 500)
    private String remarks;


    // 3. Shipment Status Information

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private ShipmentStatus previousStatus;

    @NotNull(message = "Shipment status is required")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ShipmentStatus status;


    // 4. Automatic Event Timestamp

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime eventTimestamp;


    // 5. Shipment Relationship (Owning Side)

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id", nullable = false)
    private Shipment shipment;

}