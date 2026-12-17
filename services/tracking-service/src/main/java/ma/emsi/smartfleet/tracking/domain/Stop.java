package ma.emsi.smartfleet.tracking.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Arrêt détecté au sein d'un trajet (vitesse quasi nulle pendant un seuil dans un rayon). */
@Entity
@Table(name = "stops", schema = "tracking",
        indexes = {@Index(columnList = "company_id, device_id, start_at")})
public class Stop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_id")
    private Long tripId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "device_id", nullable = false, length = 100)
    private String deviceId;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at")
    private Instant endAt;

    @Column(name = "duration_s", nullable = false)
    private Long durationS = 0L;

    @Column(name = "lat")
    private Double lat;

    @Column(name = "lon")
    private Double lon;

    @Column(name = "radius_m", nullable = false)
    private Integer radiusM = 60;

    protected Stop() {
    }

    public Stop(Long tripId, Long companyId, String deviceId, Instant startAt) {
        this.tripId = tripId;
        this.companyId = companyId;
        this.deviceId = deviceId;
        this.startAt = startAt;
    }

    public Long getId() {
        return id;
    }

    public Long getTripId() {
        return tripId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public Instant getEndAt() {
        return endAt;
    }

    public Long getDurationS() {
        return durationS;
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

    public void setEndAt(Instant endAt) {
        this.endAt = endAt;
    }

    public void setDurationS(Long durationS) {
        this.durationS = durationS;
    }

    public void setLat(Double lat) {
        this.lat = lat;
    }

    public void setLon(Double lon) {
        this.lon = lon;
    }

    public void setRadiusM(Integer radiusM) {
        this.radiusM = radiusM;
    }
}
