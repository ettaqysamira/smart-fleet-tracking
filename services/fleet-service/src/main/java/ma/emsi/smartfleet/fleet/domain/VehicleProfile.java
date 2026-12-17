package ma.emsi.smartfleet.fleet.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/** Profil camion : gabarit, poids, consommation. */
@Entity
@Table(name = "vehicle_profiles", schema = "fleet")
public class VehicleProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "max_weight_kg", nullable = false)
    private Integer maxWeightKg;

    @Column(name = "height_cm", nullable = false)
    private Integer heightCm;

    @Column(name = "width_cm", nullable = false)
    private Integer widthCm;

    @Column(name = "length_cm", nullable = false)
    private Integer lengthCm;

    @Column(name = "payload_kg", nullable = false)
    private Integer payloadKg;

    @Column(name = "consumption_l_per_100km", nullable = false)
    private BigDecimal consumptionLPer100Km;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected VehicleProfile() {
    }

    public VehicleProfile(Long companyId, String name, Integer maxWeightKg,
                          Integer heightCm, Integer widthCm, Integer lengthCm,
                          Integer payloadKg, BigDecimal consumptionLPer100Km) {
        this.companyId = companyId;
        this.name = name;
        this.maxWeightKg = maxWeightKg;
        this.heightCm = heightCm;
        this.widthCm = widthCm;
        this.lengthCm = lengthCm;
        this.payloadKg = payloadKg;
        this.consumptionLPer100Km = consumptionLPer100Km;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getName() { return name; }
    public Integer getMaxWeightKg() { return maxWeightKg; }
    public Integer getHeightCm() { return heightCm; }
    public Integer getWidthCm() { return widthCm; }
    public Integer getLengthCm() { return lengthCm; }
    public Integer getPayloadKg() { return payloadKg; }
    public BigDecimal getConsumptionLPer100Km() { return consumptionLPer100Km; }
    public Instant getCreatedAt() { return createdAt; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setName(String name) { this.name = name; }
    public void setMaxWeightKg(Integer maxWeightKg) { this.maxWeightKg = maxWeightKg; }
    public void setHeightCm(Integer heightCm) { this.heightCm = heightCm; }
    public void setWidthCm(Integer widthCm) { this.widthCm = widthCm; }
    public void setLengthCm(Integer lengthCm) { this.lengthCm = lengthCm; }
    public void setPayloadKg(Integer payloadKg) { this.payloadKg = payloadKg; }
    public void setConsumptionLPer100Km(BigDecimal consumptionLPer100Km) { this.consumptionLPer100Km = consumptionLPer100Km; }
}
