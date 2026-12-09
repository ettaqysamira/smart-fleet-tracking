package ma.emsi.smartfleet.tracking.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Alerte de suivi (excès de vitesse, arrêt prolongé, perte de signal, geofence). */
@Entity
@Table(name = "alerts", schema = "tracking",
        indexes = {@Index(columnList = "company_id, acknowledged, triggered_at"),
                   @Index(columnList = "device_id, triggered_at")})
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "device_id", nullable = false, length = 100)
    private String deviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AlertType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AlertSeverity severity;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "triggered_at", nullable = false)
    private Instant triggeredAt = Instant.now();

    @Column(name = "acknowledged", nullable = false)
    private boolean acknowledged = false;

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "position_id")
    private Long positionId;

    @Column(name = "zone_id")
    private Long zoneId;

    protected Alert() {
    }

    public Alert(Long companyId, String deviceId, AlertType type, AlertSeverity severity,
                 String message, Instant triggeredAt, Long positionId, Long zoneId) {
        this.companyId = companyId;
        this.deviceId = deviceId;
        this.type = type;
        this.severity = severity;
        this.message = message;
        this.triggeredAt = triggeredAt;
        this.positionId = positionId;
        this.zoneId = zoneId;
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

    public AlertType getType() {
        return type;
    }

    public AlertSeverity getSeverity() {
        return severity;
    }

    public String getMessage() {
        return message;
    }

    public Instant getTriggeredAt() {
        return triggeredAt;
    }

    public boolean isAcknowledged() {
        return acknowledged;
    }

    public Instant getAcknowledgedAt() {
        return acknowledgedAt;
    }

    public Long getPositionId() {
        return positionId;
    }

    public Long getZoneId() {
        return zoneId;
    }

    public void acknowledge() {
        this.acknowledged = true;
        this.acknowledgedAt = Instant.now();
    }
}