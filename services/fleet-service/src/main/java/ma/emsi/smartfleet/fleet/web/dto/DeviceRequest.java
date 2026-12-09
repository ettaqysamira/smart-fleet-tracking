package ma.emsi.smartfleet.fleet.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Requête de dispositif GPS. */
public record DeviceRequest(
        @NotBlank String label,
        String kind,
        String serial,
        Long vehicleId) {
}