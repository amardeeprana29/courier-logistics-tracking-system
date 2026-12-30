package com.courier.logistics.dto;

import java.time.Instant;

public record AiAssistantResponse(

        String answer,
        Instant timestamp

) {
}