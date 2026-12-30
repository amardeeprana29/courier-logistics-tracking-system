
package com.courier.logistics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.courier.logistics.enums.VehicleType;

import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "delivery_agents",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_agent_email", columnNames = "email"),
        @UniqueConstraint(name = "uk_agent_contact", columnNames = "contact"),
        @UniqueConstraint(name = "uk_agent_vehicle_number", columnNames = "vehicle_number"),
        @UniqueConstraint(name = "uk_agent_license_number", columnNames = "license_number")
    }
)
@Getter
@Setter
@NoArgsConstructor
public class DeliveryAgent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Agent name is required")
    @Size(max = 100, message = "Name cannot exceed 100 characters")
    @Column(nullable = false, length = 100)
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Please provide a valid email")
    @Column(nullable = false)
    private String email;

    @NotBlank(message = "Contact is required")
    @Pattern(regexp = "^[0-9]{10}$", message = "Contact must contain exactly 10 digits")
    @Column(nullable = false, length = 10)
    private String contact;

    @NotBlank(message = "Vehicle number is required")
    @Column(name = "vehicle_number", nullable = false)
    private String vehicleNumber;

    @NotNull(message = "Vehicle type is required")
    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false)
    private VehicleType vehicleType;

    @NotBlank(message = "License number is required")
    @Column(name = "license_number", nullable = false)
    private String licenseNumber;

    @Column(nullable = false)
    private boolean availabilityStatus = false;

    @DecimalMin(value = "0.0", message = "Rating cannot be less than 0")
    @DecimalMax(value = "5.0", message = "Rating cannot exceed 5")
    @Column(nullable = false)
    private Double rating = 0.0;

    @Column(nullable = false)
    private boolean active = true;
}
