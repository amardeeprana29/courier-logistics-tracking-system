package com.courier.logistics.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.courier.logistics.enums.WarehouseStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "warehouses",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_warehouse_code",
            columnNames = "warehouse_code"
        ),
        @UniqueConstraint(
            name = "uk_warehouse_email",
            columnNames = "email"
        ),
        @UniqueConstraint(
            name = "uk_warehouse_contact",
            columnNames = "contact"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Warehouse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Warehouse name is required")
    @Size(max = 100, message = "Warehouse name cannot exceed 100 characters")
    @Column(name = "warehouse_name", nullable = false, length = 100)
    private String warehouseName;

    @NotBlank(message = "Warehouse code is required")
    @Size(max = 30, message = "Warehouse code cannot exceed 30 characters")
    @Column(name = "warehouse_code", nullable = false, length = 30)
    private String warehouseCode;

    @Email(message = "Please enter a valid email address")
    @Column(name = "email", unique = true, length = 100)
    private String email;

    @NotBlank(message = "Contact number is required")
    @Pattern(regexp = "^[0-9]{10}$",
             message = "Contact must contain exactly 10 digits")
    @Column(name = "contact", nullable = false, unique = true, length = 10)
    private String contact;

    @NotBlank(message = "Address is required")
    @Size(max = 255, message = "Address cannot exceed 255 characters")
    @Column(name = "address", nullable = false, length = 255)
    private String address;

    @NotBlank(message = "City is required")
    @Size(max = 100, message = "City cannot exceed 100 characters")
    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @NotBlank(message = "State is required")
    @Size(max = 100, message = "State cannot exceed 100 characters")
    @Column(name = "state", nullable = false, length = 100)
    private String state;

    @NotBlank(message = "Pincode is required")
    @Pattern(regexp = "^[0-9]{6}$",
             message = "Pincode must contain exactly 6 digits")
    @Column(name = "pincode", nullable = false, length = 6)
    private String pincode;

    @NotNull(message = "Package capacity is required")
    @Positive(message = "Package capacity must be greater than zero")
    @Column(name = "capacity", nullable = false)
    private Integer capacity;

    @NotNull(message = "Weight capacity is required")
    @DecimalMin(value = "0.01",
                message = "Weight capacity must be greater than zero")
    @Digits(integer = 10, fraction = 2,
            message = "Weight capacity can have at most 2 decimal places")
    @Column(name = "capacity_weight", nullable = false, precision = 12, scale = 2)
    private BigDecimal capacityWeight;

    @NotNull(message = "Current occupancy is required")
    @Min(value = 0, message = "Current occupancy cannot be negative")
    @Column(name = "current_occupancy", nullable = false)
    private Integer currentOccupancy = 0;

    @NotNull(message = "Current weight is required")
    @DecimalMin(value = "0.00",
                message = "Current weight cannot be negative")
    @Digits(integer = 10, fraction = 2,
            message = "Current weight can have at most 2 decimal places")
    @Column(name = "current_weight", nullable = false, precision = 12, scale = 2)
    private BigDecimal currentWeight = BigDecimal.ZERO;

    @NotNull(message = "Operational status is required")
    @Enumerated(EnumType.STRING)
    @Column(name = "operational_status", nullable = false, length = 20)
    private WarehouseStatus operationalStatus = WarehouseStatus.OPEN;

    @NotNull(message = "Active status is required")
    @Column(name = "active", nullable = false)
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        createdAt = now;
        updatedAt = now;

        if (currentOccupancy == null) {
            currentOccupancy = 0;
        }

        if (currentWeight == null) {
            currentWeight = BigDecimal.ZERO;
        }

        if (operationalStatus == null) {
            operationalStatus = WarehouseStatus.OPEN;
        }

        if (active == null) {
            active = true;
        }
    }

    @PreUpdate
    protected void onUpdate() {

        updatedAt = LocalDateTime.now();
    }

}
