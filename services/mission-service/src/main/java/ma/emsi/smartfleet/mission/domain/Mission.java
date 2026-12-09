package ma.emsi.smartfleet.mission.domain;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Mission de transport : un camion + un chauffeur pour une expédition.
 * Isolation stricte par company_id ; toute modification génère un audit.
 */
@Entity
@Table(name = "missions", schema = "mission")
public class Mission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 40)
    private String reference;

    @Column(name = "shipment_id")
    private Long shipmentId;

    @Column(name = "driver_id", nullable = false)
    private Long driverId;

    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MissionStatus status = MissionStatus.BROUILLON;

    @Column(name = "origin_name", length = 120)
    private String originName;

    @Column(name = "origin_lat")
    private Double originLat;

    @Column(name = "origin_lon")
    private Double originLon;

    @Column(name = "dest_name", length = 120)
    private String destName;

    @Column(name = "dest_lat")
    private Double destLat;

    @Column(name = "dest_lon")
    private Double destLon;

    @Column(name = "cargo_description", length = 255)
    private String cargoDescription;

    @Column(name = "cargo_weight_kg")
    private Integer cargoWeightKg;

    @Column(name = "route_id", length = 40)
    private String routeId;

    @Column(name = "route_distance_km")
    private Double routeDistanceKm;

    @Column(name = "route_duration_min")
    private Double routeDurationMin;

    @Column(name = "route_justification", length = 1000)
    private String routeJustification;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "proof_url", length = 500)
    private String proofUrl;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "created_by", length = 120)
    private String createdBy;

    protected Mission() {
    }

    public Mission(Long companyId, String reference, Long shipmentId, Long driverId,
                   Long vehicleId, String originName, Double originLat, Double originLon,
                   String destName, Double destLat, Double destLon,
                   String cargoDescription, Integer cargoWeightKg, String createdBy) {
        this.companyId = companyId;
        this.reference = reference;
        this.shipmentId = shipmentId;
        this.driverId = driverId;
        this.vehicleId = vehicleId;
        this.originName = originName;
        this.originLat = originLat;
        this.originLon = originLon;
        this.destName = destName;
        this.destLat = destLat;
        this.destLon = destLon;
        this.cargoDescription = cargoDescription;
        this.cargoWeightKg = cargoWeightKg;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getReference() { return reference; }
    public Long getShipmentId() { return shipmentId; }
    public Long getDriverId() { return driverId; }
    public Long getVehicleId() { return vehicleId; }
    public MissionStatus getStatus() { return status; }
    public String getOriginName() { return originName; }
    public Double getOriginLat() { return originLat; }
    public Double getOriginLon() { return originLon; }
    public String getDestName() { return destName; }
    public Double getDestLat() { return destLat; }
    public Double getDestLon() { return destLon; }
    public String getCargoDescription() { return cargoDescription; }
    public Integer getCargoWeightKg() { return cargoWeightKg; }
    public String getRouteId() { return routeId; }
    public Double getRouteDistanceKm() { return routeDistanceKm; }
    public Double getRouteDurationMin() { return routeDurationMin; }
    public String getRouteJustification() { return routeJustification; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public String getProofUrl() { return proofUrl; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getCreatedBy() { return createdBy; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setReference(String reference) { this.reference = reference; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public void setStatus(MissionStatus status) { this.status = status; }
    public void setOriginName(String originName) { this.originName = originName; }
    public void setOriginLat(Double originLat) { this.originLat = originLat; }
    public void setOriginLon(Double originLon) { this.originLon = originLon; }
    public void setDestName(String destName) { this.destName = destName; }
    public void setDestLat(Double destLat) { this.destLat = destLat; }
    public void setDestLon(Double destLon) { this.destLon = destLon; }
    public void setCargoDescription(String cargoDescription) { this.cargoDescription = cargoDescription; }
    public void setCargoWeightKg(Integer cargoWeightKg) { this.cargoWeightKg = cargoWeightKg; }
    public void setRouteId(String routeId) { this.routeId = routeId; }
    public void setRouteDistanceKm(Double routeDistanceKm) { this.routeDistanceKm = routeDistanceKm; }
    public void setRouteDurationMin(Double routeDurationMin) { this.routeDurationMin = routeDurationMin; }
    public void setRouteJustification(String routeJustification) { this.routeJustification = routeJustification; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public void setProofUrl(String proofUrl) { this.proofUrl = proofUrl; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
