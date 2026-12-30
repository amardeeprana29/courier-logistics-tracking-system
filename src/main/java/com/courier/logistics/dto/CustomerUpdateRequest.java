package com.courier.logistics.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CustomerUpdateRequest {

    private String name;
    private String email;
    private String contact;
    private String address;
}