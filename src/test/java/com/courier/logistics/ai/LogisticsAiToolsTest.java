package com.courier.logistics.ai;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.ShipmentService;
import com.courier.logistics.service.TrackingHistoryService;

class LogisticsAiToolsTest {

    private ShipmentService shipmentService;
    private TrackingHistoryService trackingHistoryService;
    private AccountPrincipal principal;
    private LogisticsAiTools tools;

    @BeforeEach
    void setUp() {

        shipmentService = mock(ShipmentService.class);

        trackingHistoryService =
                mock(TrackingHistoryService.class);

        principal = mock(AccountPrincipal.class);

        tools = new LogisticsAiTools(
                shipmentService,
                trackingHistoryService,
                principal);
    }

    // 1. Reject null tracking number

    @Test
    void shouldRejectNullTrackingNumber() {

        assertEquals(
                "A valid tracking number is required.",
                tools.getShipmentStatus(null));

        verifyNoInteractions(shipmentService);
    }

    // 2. Reject blank tracking number

    @Test
    void shouldRejectBlankTrackingNumber() {

        assertEquals(
                "A valid tracking number is required.",
                tools.getShipmentStatus("   "));

        verifyNoInteractions(shipmentService);
    }

    // 3. Reject excessively long tracking number

    @Test
    void shouldRejectLongTrackingNumber() {

        assertEquals(
                "A valid tracking number is required.",
                tools.getShipmentStatus("A".repeat(101)));

        verifyNoInteractions(shipmentService);
    }

    // 4. Reject null tracking history number

    @Test
    void shouldRejectNullHistoryTrackingNumber() {

        assertEquals(
                "A valid tracking number is required.",
                tools.getShipmentTrackingHistory(null));

        verifyNoInteractions(trackingHistoryService);
    }

    // 5. Reject blank tracking history number

    @Test
    void shouldRejectBlankHistoryTrackingNumber() {

        assertEquals(
                "A valid tracking number is required.",
                tools.getShipmentTrackingHistory("   "));

        verifyNoInteractions(trackingHistoryService);
    }

    // 6. Reject excessively long history tracking number

    @Test
    void shouldRejectLongHistoryTrackingNumber() {

        assertEquals(
                "A valid tracking number is required.",
                tools.getShipmentTrackingHistory(
                        "A".repeat(101)));

        verifyNoInteractions(trackingHistoryService);
    }

    // 7. Require authenticated principal

    @Test
    void shouldRejectMissingPrincipal() {

        assertThrows(
                NullPointerException.class,
                () -> new LogisticsAiTools(
                        shipmentService,
                        trackingHistoryService,
                        null));
    }
}