package ma.emsi.smartfleet.mission.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Historique immuable des changements de statut d'une mission. */
@Entity
@Table(name = "mission_status_history", schema = "mission")
public class MissionStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mission_id", nullable = false)
    private Long missionId;

    @Column(name = "from_status", length = 20)
    private String fromStatus;

    @Column(name = "to_status", length = 20, nullable = false)
    private String toStatus;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt = Instant.now();

    @Column(name = "changed_by", length = 120)
    private String changedBy;

    @Column(name = "reason", length = 500)
    private String reason;

    protected MissionStatusHistory() {
    }

    public MissionStatusHistory(Long missionId, String fromStatus, String toStatus,
                                String changedBy, String reason) {
        this.missionId = missionId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public Long getMissionId() { return missionId; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public Instant getChangedAt() { return changedAt; }
    public String getChangedBy() { return changedBy; }
    public String getReason() { return reason; }

    public void setId(Long id) { this.id = id; }
    public void setMissionId(Long missionId) { this.missionId = missionId; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }
    public void setChangedAt(Instant changedAt) { this.changedAt = changedAt; }
    public void setChangedBy(String changedBy) { this.changedBy = changedBy; }
    public void setReason(String reason) { this.reason = reason; }
}
