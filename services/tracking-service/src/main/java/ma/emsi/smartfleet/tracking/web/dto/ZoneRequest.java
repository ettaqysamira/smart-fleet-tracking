package ma.emsi.smartfleet.tracking.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.emsi.smartfleet.tracking.domain.ZoneType;

import java.util.List;

/** Requête de création d'une zone de geofencing (cercle ou polygone). */
public record ZoneRequest(
        @NotBlank String name,
        @NotNull ZoneType type,
        @DecimalMin("-90") @DecimalMax("90") Double centerLat,
        @DecimalMin("-180") @DecimalMax("180") Double centerLon,
        @DecimalMin("0") Integer radiusM,
        List<@DecimalMin("-90") @DecimalMax("90") Double> polygonLats,
        List<@DecimalMin("-180") @DecimalMax("180") Double> polygonLons,
        Integer minDwellMin) {
}