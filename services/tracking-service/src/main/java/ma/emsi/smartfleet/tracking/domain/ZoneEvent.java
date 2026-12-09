package ma.emsi.smartfleet.tracking.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Entrée ou sortie d'un véhicule dans une zone de geofencing. */
@Entity
@Table(name = "zone_events", schema = "tracking",
        indexes = {@Index(columnList = "device_id, occurred_at")})
public class ZoneEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "zone_id")
    private Long zoneId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "device_id", nullable = false, length = 100)
    private String deviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ZoneEventType type;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "position_id")
    private Long positionId;

    protected ZoneEvent() {
    }

    public ZoneEvent(Long zoneId, Long companyId, String deviceId,
                     ZoneEventType type, Instant occurredAt, Long positionId) {
        this.zoneId = zoneId;
        this.companyId = companyId;
        this.deviceId = deviceId;
        this.type = type;
        this.occurredAt = occurredAt;
        this.positionId = positionId;
    }

    public Long getId() {
        return id;
    }

    public Long getZoneId() {
        return zoneId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public ZoneEventType getType() {
        return type;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Long getPositionId() {
        return positionId;
    }
}