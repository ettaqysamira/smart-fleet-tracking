package ma.emsi.smartfleet.tracking.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Trajet : suite de positions d'un véhicule sur une période contiguë. */
@Entity
@Table(name = "trips", schema = "tracking",
        indexes = {@Index(columnList = "company_id, device_id, start_at")})
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "device_id", nullable = false, length = 100)
    private String deviceId;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at")
    private Instant endAt;

    @Column(name = "distance_m", nullable = false)
    private Double distanceM = 0.0;

    @Column(name = "duration_s", nullable = false)
    private Long durationS = 0L;

    @Column(name = "avg_speed_kmh", nullable = false)
    private Double avgSpeedKmh = 0.0;

    @Column(name = "departure_point_id")
    private Long departurePointId;

    @Column(name = "arrival_point_id")
    private Long arrivalPointId;

    protected Trip() {
    }

    public Trip(Long companyId, String deviceId, Instant startAt, Instant endAt) {
        this.companyId = companyId;
        this.deviceId = deviceId;
        this.startAt = startAt;
        this.endAt = endAt;
    }

    public Long getId() {
        return id;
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

    public Double getDistanceM() {
        return distanceM;
    }

    public Long getDurationS() {
        return durationS;
    }

    public Double getAvgSpeedKmh() {
        return avgSpeedKmh;
    }

    public Long getDeparturePointId() {
        return departurePointId;
    }

    public Long getArrivalPointId() {
        return arrivalPointId;
    }

    public void setEndAt(Instant endAt) {
        this.endAt = endAt;
    }

    public void setDistanceM(Double distanceM) {
        this.distanceM = distanceM;
    }

    public void setDurationS(Long durationS) {
        this.durationS = durationS;
    }

    public void setAvgSpeedKmh(Double avgSpeedKmh) {
        this.avgSpeedKmh = avgSpeedKmh;
    }

    public void setDeparturePointId(Long departurePointId) {
        this.departurePointId = departurePointId;
    }

    public void setArrivalPointId(Long arrivalPointId) {
        this.arrivalPointId = arrivalPointId;
    }
}
