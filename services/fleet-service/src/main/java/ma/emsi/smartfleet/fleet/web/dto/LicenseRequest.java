package ma.emsi.smartfleet.fleet.web.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;

/** Requête de permis de conduire. */
public record LicenseRequest(
        @NotBlank String category,
        @NotBlank String number,
        LocalDate issuedAt,
        LocalDate expiresAt) {
}