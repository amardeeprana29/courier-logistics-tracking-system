package com.courier.logistics.dto;

public record CustomerSelfUpdateRequest(
        String name,
        String contact,
        String address) {
}