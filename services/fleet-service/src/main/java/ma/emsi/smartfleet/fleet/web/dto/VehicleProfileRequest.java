package ma.emsi.smartfleet.fleet.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Requête de profil camion. */
public record VehicleProfileRequest(
        @NotBlank String name,
        Integer maxWeightKg,
        Integer heightCm,
        Integer widthCm,
        Integer lengthCm,
        Integer payloadKg,
        Double consumptionLPer100Km) {
}