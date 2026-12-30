package com.courier.logistics.ai;

import java.util.List;
import java.util.Objects;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import com.courier.logistics.dto.ShipmentResponse;
import com.courier.logistics.dto.TrackingHistoryResponse;
import com.courier.logistics.exception.ShipmentNotFoundException;
import com.courier.logistics.exception.NoTrackingHistoryFoundException;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.ShipmentService;
import com.courier.logistics.service.TrackingHistoryService;

public class LogisticsAiTools {

    private final ShipmentService shipmentService;
    private final TrackingHistoryService trackingHistoryService;
    private final AccountPrincipal principal;

    public LogisticsAiTools(
            ShipmentService shipmentService,
            TrackingHistoryService trackingHistoryService,
            AccountPrincipal principal) {

        this.shipmentService = shipmentService;
        this.trackingHistoryService = trackingHistoryService;
        this.principal = Objects.requireNonNull(principal);
    }

    // Tool 1 - Get Authorized Shipment Status

    @Tool(description = """
            Retrieve the verified current shipment status,
            scheduled delivery date and actual delivery timestamp
            using a shipment tracking number.
            Only authorized shipment information is available.
            """)
    public String getShipmentStatus(
            @ToolParam(description = "Shipment tracking number")
            String trackingNo) {

        if (trackingNo == null || trackingNo.isBlank()
                || trackingNo.length() > 100) {

            return "A valid tracking number is required.";
        }

        try {

            ShipmentResponse shipment = Objects.requireNonNull(
                    shipmentService
                        .getAuthorizedShipmentByTrackingNo(
                                trackingNo, principal)
                        .getBody())
                    .getData();

            return """
                    Tracking Number: %s
                    Current Status: %s
                    Scheduled Delivery Date: %s
                    Actual Delivery Timestamp: %s
                    """.formatted(
                            shipment.getTrackingNo(),
                            shipment.getStatus(),
                            shipment.getDeliveryDate(),
                            shipment.getDeliveredAt());

        } catch (ShipmentNotFoundException ex) {

            return "Shipment information is unavailable.";
        }
    }


    // Tool 2 - Get Authorized Shipment Tracking History

    @Tool(description = """
            Retrieve verified tracking history events for a shipment
            using its tracking number. Returns status transitions
            and timestamps for authorized shipments.
            """)
    public String getShipmentTrackingHistory(
            @ToolParam(description = "Shipment tracking number")
            String trackingNo) {

        if (trackingNo == null || trackingNo.isBlank()
                || trackingNo.length() > 100) {

            return "A valid tracking number is required.";
        }

        try {

            List<TrackingHistoryResponse> history =
                    Objects.requireNonNull(
                        trackingHistoryService
                            .getAuthorizedTrackingHistoryByTrackingNo(
                                    trackingNo, principal)
                            .getBody())
                        .getData();

            StringBuilder result = new StringBuilder();

            result.append("Tracking Number: ")
                    .append(trackingNo)
                    .append("\n");

            result.append("Total Events: ")
                    .append(history.size())
                    .append("\n");

            // Limit model input to the latest 20 events

            int start = Math.max(0, history.size() - 20);

            for (int i = start; i < history.size(); i++) {

                TrackingHistoryResponse event = history.get(i);

                result.append("\nEvent: ")
                        .append(i + 1)
                        .append("\nPrevious Status: ")
                        .append(event.getPreviousStatus())
                        .append("\nCurrent Status: ")
                        .append(event.getStatus())
                        .append("\nTimestamp: ")
                        .append(event.getEventTimestamp())
                        .append("\n");
            }

            return result.toString();

        } catch (NoTrackingHistoryFoundException
                | ShipmentNotFoundException ex) {

            return "Shipment tracking history is unavailable.";
        }
    }
}