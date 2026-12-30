package com.courier.logistics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.courier.logistics.enums.PaymentMethod;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class ShipmentRequest {

    // 1. Existing Entity References

    @NotNull(message = "Customer ID is required")
    @Positive(message = "Customer ID must be positive")
    private Long customerId;

    @NotNull(message = "Delivery agent ID is required")
    @Positive(message = "Delivery agent ID must be positive")
    private Long deliveryAgentId;

    @NotNull(message = "Warehouse ID is required")
    @Positive(message = "Warehouse ID must be positive")
    private Long warehouseId;


    // 2. Shipment Information

    @NotBlank(message = "Source is required")
    @Size(max = 100)
    private String source;

    @NotBlank(message = "Destination is required")
    @Size(max = 100)
    private String destination;

    @NotNull(message = "Weight is required")
    @DecimalMin(value = "0.01", message = "Weight must be positive")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal weight;


    // 3. Sender Information

    @NotBlank(message = "Sender name is required")
    @Size(max = 100)
    private String senderName;

    @NotBlank(message = "Sender contact is required")
    @Pattern(regexp = "^[0-9]{10}$",
             message = "Contact must contain exactly 10 digits")
    private String senderContact;

    @NotBlank(message = "Pickup address is required")
    @Size(max = 255)
    private String pickupAddress;

    @NotBlank(message = "Pickup pincode is required")
    @Pattern(regexp = "^[0-9]{6}$",
             message = "Pincode must contain exactly 6 digits")
    private String pickupPincode;


    // 4. Receiver Information

    @NotBlank(message = "Receiver name is required")
    @Size(max = 100)
    private String receiverName;

    @NotBlank(message = "Receiver contact is required")
    @Pattern(regexp = "^[0-9]{10}$",
             message = "Contact must contain exactly 10 digits")
    private String receiverContact;

    @NotBlank(message = "Delivery address is required")
    @Size(max = 255)
    private String deliveryAddress;

    @NotBlank(message = "Delivery pincode is required")
    @Pattern(regexp = "^[0-9]{6}$",
             message = "Pincode must contain exactly 6 digits")
    private String deliveryPincode;


    // 5. Delivery Information

    @NotNull(message = "Delivery date is required")
    @FutureOrPresent(message = "Delivery date cannot be in the past")
    private LocalDate deliveryDate;

    @Size(max = 500)
    private String specialInstructions;


    // 6. Payment Information

    @NotNull(message = "Payment method is required")
    private PaymentMethod paymentMethod;


    // 7. Package Information

    @Valid
    @NotNull(message = "Package information is required")
    private PackageRequest packageEntity;
}