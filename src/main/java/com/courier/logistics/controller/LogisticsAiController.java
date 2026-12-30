package com.courier.logistics.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.courier.logistics.dto.AiAssistantRequest;
import com.courier.logistics.dto.AiAssistantResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.LogisticsAiService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "courier.ai.enabled",
        havingValue = "true"
)
@PreAuthorize("@businessAccessPolicy.isBusinessUser(authentication)")
public class LogisticsAiController {

    private final LogisticsAiService logisticsAiService;

    // API 82 - AI-Powered Logistics Assistant

    @PostMapping("/assistant")
    public ResponseEntity<ResponseStructure<AiAssistantResponse>>
            askAssistant(
                    @Valid @RequestBody AiAssistantRequest request,
                    @AuthenticationPrincipal AccountPrincipal principal) {

        AiAssistantResponse response =
                logisticsAiService.askAssistant(request, principal);

        ResponseStructure<AiAssistantResponse> structure =
                new ResponseStructure<>();

        structure.setStatusCode(HttpStatus.OK.value());
        structure.setMessage("AI response generated successfully");
        structure.setData(response);

        return ResponseEntity.ok(structure);
    }
}