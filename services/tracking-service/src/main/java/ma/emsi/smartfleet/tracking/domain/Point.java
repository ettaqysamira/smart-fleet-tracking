package ma.emsi.smartfleet.tracking.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Point géographique nommé et réutilisable entre plusieurs trajets. */
@Entity
@Table(name = "points", schema = "tracking",
        uniqueConstraints = @UniqueConstraint(name = "uq_points_company_name", columnNames = {"company_id", "name"}))
public class Point {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false)
    private Double lat;

    @Column(nullable = false)
    private Double lon;

    @Column(name = "radius_m", nullable = false)
    private Integer radiusM = 150;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Point() {
    }

    public Point(Long companyId, String name, Double lat, Double lon, Integer radiusM) {
        this.companyId = companyId;
        this.name = name;
        this.lat = lat;
        this.lon = lon;
        this.radiusM = radiusM != null ? radiusM : 150;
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

    public Double getLat() {
        return lat;
    }

    public Double getLon() {
        return lon;
    }

    public Integer getRadiusM() {
        return radiusM;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
