package ma.emsi.smartfleet.mission.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Expédition : demande de transport (collecte et livraison) émise par un client. */
@Entity
@Table(name = "shipments", schema = "mission")
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 40)
    private String reference;

    @Column(name = "client_id")
    private Long clientId;

    @Column(name = "origin_name", length = 120, nullable = false)
    private String originName;

    @Column(name = "origin_lat")
    private Double originLat;

    @Column(name = "origin_lon")
    private Double originLon;

    @Column(name = "dest_name", length = 120, nullable = false)
    private String destName;

    @Column(name = "dest_lat")
    private Double destLat;

    @Column(name = "dest_lon")
    private Double destLon;

    @Column(name = "cargo_description", length = 255)
    private String cargoDescription;

    @Column(name = "cargo_weight_kg")
    private Integer cargoWeightKg;

    @Column(name = "pickup_at")
    private Instant pickupAt;

    @Column(name = "delivery_at")
    private Instant deliveryAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShipmentStatus status = ShipmentStatus.BROUILLON;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Shipment() {
    }

    public Shipment(Long companyId, String reference, Long clientId, String originName,
                    Double originLat, Double originLon, String destName, Double destLat,
                    Double destLon, String cargoDescription, Integer cargoWeightKg,
                    Instant pickupAt, Instant deliveryAt) {
        this.companyId = companyId;
        this.reference = reference;
        this.clientId = clientId;
        this.originName = originName;
        this.originLat = originLat;
        this.originLon = originLon;
        this.destName = destName;
        this.destLat = destLat;
        this.destLon = destLon;
        this.cargoDescription = cargoDescription;
        this.cargoWeightKg = cargoWeightKg;
        this.pickupAt = pickupAt;
        this.deliveryAt = deliveryAt;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getReference() { return reference; }
    public Long getClientId() { return clientId; }
    public String getOriginName() { return originName; }
    public Double getOriginLat() { return originLat; }
    public Double getOriginLon() { return originLon; }
    public String getDestName() { return destName; }
    public Double getDestLat() { return destLat; }
    public Double getDestLon() { return destLon; }
    public String getCargoDescription() { return cargoDescription; }
    public Integer getCargoWeightKg() { return cargoWeightKg; }
    public Instant getPickupAt() { return pickupAt; }
    public Instant getDeliveryAt() { return deliveryAt; }
    public ShipmentStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setReference(String reference) { this.reference = reference; }
    public void setClientId(Long clientId) { this.clientId = clientId; }
    public void setOriginName(String originName) { this.originName = originName; }
    public void setOriginLat(Double originLat) { this.originLat = originLat; }
    public void setOriginLon(Double originLon) { this.originLon = originLon; }
    public void setDestName(String destName) { this.destName = destName; }
    public void setDestLat(Double destLat) { this.destLat = destLat; }
    public void setDestLon(Double destLon) { this.destLon = destLon; }
    public void setCargoDescription(String cargoDescription) { this.cargoDescription = cargoDescription; }
    public void setCargoWeightKg(Integer cargoWeightKg) { this.cargoWeightKg = cargoWeightKg; }
    public void setPickupAt(Instant pickupAt) { this.pickupAt = pickupAt; }
    public void setDeliveryAt(Instant deliveryAt) { this.deliveryAt = deliveryAt; }
    public void setStatus(ShipmentStatus status) { this.status = status; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
