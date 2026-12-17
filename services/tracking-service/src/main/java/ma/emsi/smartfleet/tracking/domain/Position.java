package ma.emsi.smartfleet.tracking.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Position GPS horodatée, rattachée à un trajet lorsqu'elle est valide. */
@Entity
@Table(name = "positions", schema = "tracking",
        indexes = {@Index(columnList = "device_id, recorded_at"),
                   @Index(columnList = "company_id, device_id, recorded_at"),
                   @Index(columnList = "trip_id, recorded_at")})
public class Position {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false, length = 100)
    private String deviceId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    /** FK logique vers le trajet segmenté auquel cette position appartient. */
    @Column(name = "trip_id")
    private Long tripId;

    @Column(nullable = false)
    private Double lat;

    @Column(nullable = false)
    private Double lon;

    @Column(nullable = false)
    private Double speedKmh;

    @Column(name = "heading")
    private Double heading;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(length = 50)
    private String source = "gps";

    @Column(nullable = false)
    private boolean simulated = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PositionStatus status = PositionStatus.VALID;

    @Column(name = "quarantine_reason", length = 200)
    private String quarantineReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Position() {
    }

    public Position(String deviceId, Long companyId, Double lat, Double lon,
                    Double speedKmh, Double heading, Instant recordedAt,
                    String source, boolean simulated, PositionStatus status, String quarantineReason) {
        this.deviceId = deviceId;
        this.companyId = companyId;
        this.lat = lat;
        this.lon = lon;
        this.speedKmh = speedKmh;
        this.heading = heading;
        this.recordedAt = recordedAt;
        this.source = source;
        this.simulated = simulated;
        this.status = status;
        this.quarantineReason = quarantineReason;
    }

    public Long getId() {
        return id;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public Long getTripId() {
        return tripId;
    }

    public Double getLat() {
        return lat;
    }

    public Double getLon() {
        return lon;
    }

    public Double getSpeedKmh() {
        return speedKmh;
    }

    public Double getHeading() {
        return heading;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public String getSource() {
        return source;
    }

    public boolean isSimulated() {
        return simulated;
    }

    public PositionStatus getStatus() {
        return status;
    }

    public String getQuarantineReason() {
        return quarantineReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setStatus(PositionStatus status) {
        this.status = status;
    }

    public void setQuarantineReason(String quarantineReason) {
        this.quarantineReason = quarantineReason;
    }

    public void setTripId(Long tripId) {
        this.tripId = tripId;
    }
}
