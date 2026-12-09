package ma.emsi.smartfleet.mission.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Journal immuable des modifications de mission (une ligne par modification). */
@Entity
@Table(name = "mission_audit", schema = "mission")
public class MissionAudit {

    public enum Action { CREATED, ASSIGNED, VALIDATED, STARTED, SUSPENDED, RESUMED,
        COMPLETED, ROUTE_UPDATED, PROOF_UPLOADED, UPDATED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mission_id", nullable = false)
    private Long missionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Action action;

    @Column(name = "field_name", length = 100)
    private String fieldName;

    @Column(name = "old_value", length = 1000)
    private String oldValue;

    @Column(name = "new_value", length = 1000)
    private String newValue;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt = Instant.now();

    @Column(name = "changed_by", length = 120)
    private String changedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Source source = Source.MANUEL;

    public enum Source { MANUEL, API }

    protected MissionAudit() {
    }

    public MissionAudit(Long missionId, Action action, String fieldName,
                        String oldValue, String newValue, String changedBy, Source source) {
        this.missionId = missionId;
        this.action = action;
        this.fieldName = fieldName;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.changedBy = changedBy;
        this.source = source;
    }

    public Long getId() { return id; }
    public Long getMissionId() { return missionId; }
    public Action getAction() { return action; }
    public String getFieldName() { return fieldName; }
    public String getOldValue() { return oldValue; }
    public String getNewValue() { return newValue; }
    public Instant getChangedAt() { return changedAt; }
    public String getChangedBy() { return changedBy; }
    public Source getSource() { return source; }

    public void setId(Long id) { this.id = id; }
    public void setMissionId(Long missionId) { this.missionId = missionId; }
    public void setAction(Action action) { this.action = action; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }
    public void setChangedAt(Instant changedAt) { this.changedAt = changedAt; }
    public void setChangedBy(String changedBy) { this.changedBy = changedBy; }
    public void setSource(Source source) { this.source = source; }
}
