package ma.emsi.smartfleet.mission.web.dto;

import ma.emsi.smartfleet.mission.domain.Shipment;
import ma.emsi.smartfleet.mission.domain.ShipmentStatus;

import java.time.Instant;

/** Réponse expédition. */
public record ShipmentResponse(
        Long id,
        Long companyId,
        String reference,
        Long clientId,
        String originName,
        Double originLat,
        Double originLon,
        String destName,
        Double destLat,
        Double destLon,
        String cargoDescription,
        Integer cargoWeightKg,
        Instant pickupAt,
        Instant deliveryAt,
        ShipmentStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static ShipmentResponse from(Shipment s) {
        return new ShipmentResponse(
                s.getId(), s.getCompanyId(), s.getReference(), s.getClientId(),
                s.getOriginName(), s.getOriginLat(), s.getOriginLon(),
                s.getDestName(), s.getDestLat(), s.getDestLon(),
                s.getCargoDescription(), s.getCargoWeightKg(),
                s.getPickupAt(), s.getDeliveryAt(), s.getStatus(),
                s.getCreatedAt(), s.getUpdatedAt());
    }
}
