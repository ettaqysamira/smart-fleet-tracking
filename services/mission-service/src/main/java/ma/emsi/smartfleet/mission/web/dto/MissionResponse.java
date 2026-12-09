package ma.emsi.smartfleet.mission.web.dto;

import ma.emsi.smartfleet.mission.domain.Mission;
import ma.emsi.smartfleet.mission.domain.MissionStatus;
import ma.emsi.smartfleet.mission.domain.MissionStop;

import java.time.Instant;
import java.util.List;

/** Réponse mission. */
public record MissionResponse(
        Long id,
        Long companyId,
        String reference,
        Long shipmentId,
        Long driverId,
        Long vehicleId,
        MissionStatus status,
        String originName,
        Double originLat,
        Double originLon,
        String destName,
        Double destLat,
        Double destLon,
        String cargoDescription,
        Integer cargoWeightKg,
        String routeId,
        Double routeDistanceKm,
        Double routeDurationMin,
        String routeJustification,
        Instant startedAt,
        Instant completedAt,
        String proofUrl,
        Instant createdAt,
        Instant updatedAt,
        String createdBy,
        List<MissionStopResponse> stops) {

    public static MissionResponse from(Mission m, List<MissionStop> stops) {
        List<MissionStopResponse> stopDtos = stops.stream().map(MissionStopResponse::from).toList();
        return new MissionResponse(
                m.getId(), m.getCompanyId(), m.getReference(), m.getShipmentId(),
                m.getDriverId(), m.getVehicleId(), m.getStatus(),
                m.getOriginName(), m.getOriginLat(), m.getOriginLon(),
                m.getDestName(), m.getDestLat(), m.getDestLon(),
                m.getCargoDescription(), m.getCargoWeightKg(),
                m.getRouteId(), m.getRouteDistanceKm(), m.getRouteDurationMin(),
                m.getRouteJustification(), m.getStartedAt(), m.getCompletedAt(),
                m.getProofUrl(), m.getCreatedAt(), m.getUpdatedAt(), m.getCreatedBy(),
                stopDtos);
    }

    public static MissionResponse from(Mission m) {
        return from(m, List.of());
    }
}
