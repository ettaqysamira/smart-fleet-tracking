package ma.emsi.smartfleet.tracking.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Position GPS émise par un dispositif (ou le simulateur, étiqueté simulé). */
public record PositionRequest(
        @NotBlank String deviceId,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double lon,
        @NotNull @DecimalMin("0") Double speedKmh,
        @DecimalMin("0") @DecimalMax("359.999") Double heading,
        @NotNull Instant recordedAt,
        String source,
        Boolean simulated) {
}