package com.courier.logistics.dto;

import java.math.BigDecimal;

import com.courier.logistics.enums.PackageType;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class PackageResponse {

    private Long id;
    private Long shipmentId;
    private PackageType packageType;
    private Integer packageCount;
    private Boolean fragile;
    private BigDecimal length;
    private BigDecimal width;
    private BigDecimal height;
    private String description;
}