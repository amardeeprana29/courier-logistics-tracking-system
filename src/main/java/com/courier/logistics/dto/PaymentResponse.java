package com.courier.logistics.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.courier.logistics.enums.PaymentMethod;
import com.courier.logistics.enums.PaymentStatus;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class PaymentResponse {

    private Long id;
    private Long shipmentId;
    private BigDecimal amount;
    private PaymentMethod paymentMethod;
    private PaymentStatus paymentStatus;
    private String transactionReference;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}