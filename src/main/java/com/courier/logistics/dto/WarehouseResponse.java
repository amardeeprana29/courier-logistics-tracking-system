
package com.courier.logistics.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.courier.logistics.enums.WarehouseStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WarehouseResponse {

    private Long id;
    private String warehouseName;
    private String warehouseCode;
    private String email;
    private String contact;
    private String address;
    private String city;
    private String state;
    private String pincode;
    private Integer capacity;
    private BigDecimal capacityWeight;
    private Integer currentOccupancy;
    private BigDecimal currentWeight;
    private WarehouseStatus operationalStatus;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
