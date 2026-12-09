package ma.emsi.smartfleet.fleet.web.dto;

import ma.emsi.smartfleet.fleet.domain.Device;

/** Réponse dispositif. */
public record DeviceResponse(
        Long id,
        Long companyId,
        String label,
        String kind,
        String serial,
        Long vehicleId) {

    public static DeviceResponse from(Device d) {
        return new DeviceResponse(d.getId(), d.getCompanyId(), d.getLabel(),
                d.getKind().name(), d.getSerial(), d.getVehicleId());
    }
}