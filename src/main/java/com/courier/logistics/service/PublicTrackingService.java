package com.courier.logistics.service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.dto.PublicTrackingResponse;
import com.courier.logistics.entity.Shipment;
import com.courier.logistics.entity.TrackingHistory;
import com.courier.logistics.repository.ShipmentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PublicTrackingService {

    private final ShipmentRepository shipmentRepository;

    private static final Pattern TRACKING_PATTERN =
            Pattern.compile("CLTS-[0-9]{8}-[0-9A-F]{12}");


    @Transactional(readOnly = true)
    public Optional<PublicTrackingResponse> trackShipment(
            String trackingNo) {

        if (trackingNo == null || trackingNo.length() > 40) {

            return Optional.empty();
        }

        String normalizedTrackingNo = trackingNo.trim()
                .toUpperCase(Locale.ROOT);

        if (!TRACKING_PATTERN.matcher(
                normalizedTrackingNo).matches()) {

            return Optional.empty();
        }

        return shipmentRepository
                .findByTrackingNo(normalizedTrackingNo)
                .map(this::convertToPublicResponse);
    }


    private PublicTrackingResponse convertToPublicResponse(
            Shipment shipment) {

        List<PublicTrackingResponse.Milestone> milestones =
                shipment.getTrackingHistory()
                        .stream()
                        .sorted(
                            Comparator.comparing(
                                TrackingHistory::getEventTimestamp)
                                .thenComparing(TrackingHistory::getId))
                        .map(history ->
                            new PublicTrackingResponse.Milestone(
                                history.getStatus(),
                                history.getEventTimestamp()))
                        .toList();

        return new PublicTrackingResponse(
                shipment.getTrackingNo(),
                shipment.getStatus(),
                shipment.getDeliveryDate(),
                milestones,
                shipment.getUpdatedAt());
    }
}