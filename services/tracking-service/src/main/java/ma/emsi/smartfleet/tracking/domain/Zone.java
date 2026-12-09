package ma.emsi.smartfleet.tracking.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Zone de geofencing (cercle ou polygone) rattachée à une entreprise. */
@Entity
@Table(name = "zones", schema = "tracking",
        indexes = {@Index(columnList = "company_id")})
public class Zone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ZoneType type;

    @Column(name = "center_lat")
    private Double centerLat;

    @Column(name = "center_lon")
    private Double centerLon;

    @Column(name = "radius_m")
    private Integer radiusM;

    @Column(name = "polygon_wkt", columnDefinition = "TEXT")
    private String polygonWkt;

    @Column(name = "min_dwell_min", nullable = false)
    private Integer minDwellMin = 10;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Zone() {
    }

    public Zone(Long companyId, String name, ZoneType type, Double centerLat,
                Double centerLon, Integer radiusM, String polygonWkt, Integer minDwellMin) {
        this.companyId = companyId;
        this.name = name;
        this.type = type;
        this.centerLat = centerLat;
        this.centerLon = centerLon;
        this.radiusM = radiusM;
        this.polygonWkt = polygonWkt;
        this.minDwellMin = minDwellMin;
    }

    public Long getId() {
        return id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public String getName() {
        return name;
    }

    public ZoneType getType() {
        return type;
    }

    public Double getCenterLat() {
        return centerLat;
    }

    public Double getCenterLon() {
        return centerLon;
    }

    public Integer getRadiusM() {
        return radiusM;
    }

    public String getPolygonWkt() {
        return polygonWkt;
    }

    public Integer getMinDwellMin() {
        return minDwellMin;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}