package com.courier.logistics.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "customers",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_customer_email",
            columnNames = "email"
        ),
        @UniqueConstraint(
            name = "uk_customer_contact",
            columnNames = "contact"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Customer name is required")
    @Size(max = 100, message = "Name cannot exceed 100 characters")
    @Column(nullable = false, length = 100)
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String email;

    @NotBlank(message = "Contact number is required")
    @Pattern(
        regexp = "^[0-9]{10}$",
        message = "Contact must contain exactly 10 digits"
    )
    @Column(nullable = false, length = 10)
    private String contact;

    @NotBlank(message = "Address is required")
    @Size(max = 500, message = "Address cannot exceed 500 characters")
    @Column(nullable = false, length = 500)
    private String address;
    
    @Column(nullable = false)
    private boolean active = true;
}

/*
 * Interview Explanation:
 * Q. Why didn't we use List<Shipment> here?
 
 * We use a unidirectional relationship because we can fetch all
 * shipments of a customer using ShipmentRepository.
 * Maintaining List<Shipment> is unnecessary and avoids
 * bidirectional mapping and JSON serialization issues.
 
 Q. How do you maintain the one-to-many relationship between Customer and Shipment?

	Expected answer: "Each customer can have multiple shipments. I maintain the relationship using @ManyToOne 
	                  in the Shipment entity, without adding List<Shipment> to Customer."
 */