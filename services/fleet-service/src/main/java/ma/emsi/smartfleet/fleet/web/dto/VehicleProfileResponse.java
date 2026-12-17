package ma.emsi.smartfleet.fleet.web.dto;

import ma.emsi.smartfleet.fleet.domain.VehicleProfile;

/** Réponse profil camion. */
public record VehicleProfileResponse(
        Long id,
        Long companyId,
        String name,
        Integer maxWeightKg,
        Integer heightCm,
        Integer widthCm,
        Integer lengthCm,
        Integer payloadKg,
        Double consumptionLPer100Km) {

    public static VehicleProfileResponse from(VehicleProfile p) {
        return new VehicleProfileResponse(p.getId(), p.getCompanyId(), p.getName(),
                p.getMaxWeightKg(), p.getHeightCm(), p.getWidthCm(), p.getLengthCm(),
                p.getPayloadKg(), p.getConsumptionLPer100Km().doubleValue());
    }
}
