package ma.emsi.smartfleet.fleet.web.dto;

import ma.emsi.smartfleet.fleet.domain.Vehicle;
import ma.emsi.smartfleet.fleet.domain.VehicleStatus;

/** Réponse véhicule. */
public record VehicleResponse(
        Long id,
        Long companyId,
        String registration,
        String brand,
        String model,
        Integer year,
        VehicleStatus status,
        Long profileId,
        Long deviceId) {

    public static VehicleResponse from(Vehicle v) {
        return new VehicleResponse(v.getId(), v.getCompanyId(), v.getRegistration(),
                v.getBrand(), v.getModel(), v.getYear(), v.getStatus(),
                v.getProfileId(), v.getDeviceId());
    }
}