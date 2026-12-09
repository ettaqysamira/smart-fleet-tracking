package ma.emsi.smartfleet.fleet.web.dto;

import ma.emsi.smartfleet.fleet.domain.DriverLicense;

import java.time.LocalDate;

/** Réponse permis de conduire. */
public record LicenseResponse(
        Long id,
        Long driverId,
        String category,
        String number,
        LocalDate issuedAt,
        LocalDate expiresAt) {

    public static LicenseResponse from(DriverLicense l) {
        return new LicenseResponse(l.getId(), l.getDriverId(), l.getCategory(),
                l.getNumber(), l.getIssuedAt(), l.getExpiresAt());
    }
}