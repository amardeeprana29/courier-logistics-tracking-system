package com.courier.logistics.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.courier.logistics.enums.ShipmentStatus;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "shipments")
@Getter
@Setter
@NoArgsConstructor
public class Shipment {

    // 1. Identification

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true,
            updatable = false, length = 40)
    private String trackingNo;


    // 2. Shipment Information

    @NotBlank(message = "Source is required")
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String source;

    @NotBlank(message = "Destination is required")
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String destination;

    @NotNull(message = "Weight is required")
    @DecimalMin(value = "0.01",
                message = "Weight must be positive")
    @Digits(integer = 10, fraction = 2)
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal weight;


    // 3. Sender Information

    @NotBlank(message = "Sender name is required")
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String senderName;

    @NotBlank(message = "Sender contact is required")
    @Pattern(regexp = "^[0-9]{10}$",
             message = "Contact must contain exactly 10 digits")
    @Column(nullable = false, length = 10)
    private String senderContact;

    @NotBlank(message = "Pickup address is required")
    @Size(max = 255)
    @Column(nullable = false, length = 255)
    private String pickupAddress;

    @NotBlank(message = "Pickup pincode is required")
    @Pattern(regexp = "^[0-9]{6}$",
             message = "Pincode must contain exactly 6 digits")
    @Column(nullable = false, length = 6)
    private String pickupPincode;


    // 4. Receiver Information

    @NotBlank(message = "Receiver name is required")
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String receiverName;

    @NotBlank(message = "Receiver contact is required")
    @Pattern(regexp = "^[0-9]{10}$",
             message = "Contact must contain exactly 10 digits")
    @Column(nullable = false, length = 10)
    private String receiverContact;

    @NotBlank(message = "Delivery address is required")
    @Size(max = 255)
    @Column(nullable = false, length = 255)
    private String deliveryAddress;

    @NotBlank(message = "Delivery pincode is required")
    @Pattern(regexp = "^[0-9]{6}$",
             message = "Pincode must contain exactly 6 digits")
    @Column(nullable = false, length = 6)
    private String deliveryPincode;


    // 5. Delivery Information

    @NotNull(message = "Delivery date is required")
    @Column(nullable = false)
    private LocalDate deliveryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ShipmentStatus status = ShipmentStatus.ORDER_PLACED;


    // 6. Existing Entity Relationships (No Cascade)

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_agent_id", nullable = false)
    private DeliveryAgent deliveryAgent;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;


    // 7. Child Entity Relationships (Cascade)

    @OneToOne(
        mappedBy = "shipment",
        cascade = {CascadeType.PERSIST, CascadeType.MERGE},
        fetch = FetchType.LAZY,
        optional = false
    )
    private Payment payment;

    @OneToOne(
        mappedBy = "shipment",
        cascade = {CascadeType.PERSIST, CascadeType.MERGE},
        fetch = FetchType.LAZY,
        optional = false
    )
    private PackageEntity packageEntity;

    @OneToMany(
        mappedBy = "shipment",
        cascade = {CascadeType.PERSIST, CascadeType.MERGE},
        fetch = FetchType.LAZY
    )
    private List<TrackingHistory> trackingHistory =
            new ArrayList<>();


    // 8. Warehouse Occupancy

    @Column(nullable = false)
    private Boolean warehouseOccupied = false;


    // 9. Automatic Timestamps

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;


    // 10. Shipment Lifecycle Timestamps

    private LocalDateTime pickedUpAt;

    private LocalDateTime deliveredAt;

    private LocalDateTime cancelledAt;


    // 11. Additional Information

    @Size(max = 500)
    @Column(length = 500)
    private String cancellationReason;

    @Size(max = 500)
    @Column(length = 500)
    private String specialInstructions;


    // 12. Relationship Helper Methods

    public void attachPayment(Payment payment) {
        this.payment = payment;
        payment.setShipment(this);
    }

    public void attachPackage(PackageEntity packageEntity) {
        this.packageEntity = packageEntity;
        packageEntity.setShipment(this);
    }

    public void addTrackingHistory(TrackingHistory history) {
        this.trackingHistory.add(history);
        history.setShipment(this);
    }
}