package ma.emsi.smartfleet.fleet.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Requête de création/mise à jour d'un véhicule. */
public record VehicleRequest(
        @NotBlank @Size(max = 20) String registration,
        String brand,
        String model,
        Integer year,
        Long profileId,
        Long deviceId) {
}