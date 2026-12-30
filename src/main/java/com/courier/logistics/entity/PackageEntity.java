package com.courier.logistics.entity;

import java.math.BigDecimal;

import com.courier.logistics.enums.PackageType;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "packages")
@Getter
@Setter
@NoArgsConstructor
public class PackageEntity {

    // 1. Identification

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // 2. Package Information

    @NotNull(message = "Package type is required")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PackageType packageType;

    @NotNull(message = "Package count is required")
    @Min(value = 1, message = "Package count must be at least 1")
    @Column(nullable = false)
    private Integer packageCount;

    @NotNull(message = "Fragile status is required")
    @Column(nullable = false)
    private Boolean fragile = false;


    // 3. Package Dimensions (in centimetres)

    @NotNull(message = "Length is required")
    @DecimalMin(value = "0.01",
                message = "Length must be positive")
    @Digits(integer = 6, fraction = 2)
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal length;

    @NotNull(message = "Width is required")
    @DecimalMin(value = "0.01",
                message = "Width must be positive")
    @Digits(integer = 6, fraction = 2)
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal width;

    @NotNull(message = "Height is required")
    @DecimalMin(value = "0.01",
                message = "Height must be positive")
    @Digits(integer = 6, fraction = 2)
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal height;


    // 4. Additional Information

    @Size(max = 500,
          message = "Description cannot exceed 500 characters")
    @Column(length = 500)
    private String description;


    // 5. Shipment Relationship (Owning Side)

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id",
                nullable = false, unique = true)
    private Shipment shipment;

}