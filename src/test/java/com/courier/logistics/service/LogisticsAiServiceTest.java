package com.courier.logistics.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.client.ResourceAccessException;

import com.courier.logistics.ai.AiRequestGuard;
import com.courier.logistics.dto.AiAssistantRequest;
import com.courier.logistics.dto.AiAssistantResponse;
import com.courier.logistics.exception.AiRateLimitException;
import com.courier.logistics.exception.AiServiceUnavailableException;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.ShipmentAccessPolicy;

class LogisticsAiServiceTest {

    private ChatClient chatClient;
    private ShipmentAccessPolicy accessPolicy;
    private AccountPrincipal principal;
    private AiRequestGuard guard;
    private LogisticsAiService service;

    @BeforeEach
    void setUp() {

        chatClient = mock(
                ChatClient.class,
                RETURNS_DEEP_STUBS);

        accessPolicy = mock(ShipmentAccessPolicy.class);

        principal = mock(AccountPrincipal.class);

        when(principal.getUsername())
                .thenReturn("customer1@courier.example");

        guard = mock(AiRequestGuard.class);

        service = new LogisticsAiService(
                chatClient,
                mock(ShipmentService.class),
                mock(TrackingHistoryService.class),
                accessPolicy,
                guard);
    }

    // 1. Successful AI response

    @Test
    void shouldReturnSuccessfulResponse() {

        when(chatClient.prompt()
                .system(anyString())
                .user(anyString())
                .tools(any(Object[].class))
                .call()
                .content())
                .thenReturn("Shipment tracking explanation.");

        AiAssistantResponse response =
                service.askAssistant(
                        new AiAssistantRequest(
                                "What is shipment tracking?"),
                        principal);

        assertEquals(
                "Shipment tracking explanation.",
                response.answer());

        assertNotNull(response.timestamp());

        verify(accessPolicy)
                .requireBusinessRole(principal);

        verify(guard).checkRateLimit(
                "customer1@courier.example");

        verify(guard).acquire();
        verify(guard).release();
    }

    // 2. Provider unavailable

    @Test
    void shouldHandleProviderFailure() {

        when(chatClient.prompt())
                .thenThrow(new ResourceAccessException(
                        "Provider unavailable"));

        assertThrows(
                AiServiceUnavailableException.class,
                () -> service.askAssistant(
                        new AiAssistantRequest("Track shipment"),
                        principal));

        verify(guard).release();
    }

    // 3. Rate limit exceeded

    @Test
    void shouldRejectRateLimitedRequest() {

        doThrow(new AiRateLimitException(
                "Rate limit exceeded"))
                .when(guard)
                .checkRateLimit(anyString());

        assertThrows(
                AiRateLimitException.class,
                () -> service.askAssistant(
                        new AiAssistantRequest("Track shipment"),
                        principal));

        verify(guard, never()).acquire();
        verify(guard, never()).release();

        verifyNoInteractions(chatClient);
    }

    // 4. Assistant busy

    @Test
    void shouldRejectWhenAssistantIsBusy() {

        doThrow(new AiServiceUnavailableException(
                "Assistant busy"))
                .when(guard).acquire();

        assertThrows(
                AiServiceUnavailableException.class,
                () -> service.askAssistant(
                        new AiAssistantRequest("Track shipment"),
                        principal));

        verify(guard, never()).release();

        verifyNoInteractions(chatClient);
    }

    // 5. Empty AI response

    @Test
    void shouldRejectEmptyResponse() {

        when(chatClient.prompt()
                .system(anyString())
                .user(anyString())
                .tools(any(Object[].class))
                .call()
                .content())
                .thenReturn(" ");

        assertThrows(
                AiServiceUnavailableException.class,
                () -> service.askAssistant(
                        new AiAssistantRequest("Track shipment"),
                        principal));

        verify(guard).release();
    }
}