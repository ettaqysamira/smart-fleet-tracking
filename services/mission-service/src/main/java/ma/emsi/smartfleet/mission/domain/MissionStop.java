package ma.emsi.smartfleet.mission.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Arrêt ordonné d'une mission (chargement ou livraison). */
@Entity
@Table(name = "mission_stops", schema = "mission")
public class MissionStop {

    public enum Type { CHARGEUR, LIVRAISON }
    public enum StopStatus { PLANIFIÉ, RÉALISÉ }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mission_id", nullable = false)
    private Long missionId;

    @Column(nullable = false)
    private Integer seq;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Type type;

    @Column(name = "location_name", length = 120, nullable = false)
    private String locationName;

    @Column(name = "lat")
    private Double lat;

    @Column(name = "lon")
    private Double lon;

    @Column(name = "planned_at")
    private Instant plannedAt;

    @Column(name = "actual_at")
    private Instant actualAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StopStatus status = StopStatus.PLANIFIÉ;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected MissionStop() {
    }

    public MissionStop(Long missionId, Integer seq, Type type, String locationName,
                       Double lat, Double lon, Instant plannedAt) {
        this.missionId = missionId;
        this.seq = seq;
        this.type = type;
        this.locationName = locationName;
        this.lat = lat;
        this.lon = lon;
        this.plannedAt = plannedAt;
    }

    public Long getId() { return id; }
    public Long getMissionId() { return missionId; }
    public Integer getSeq() { return seq; }
    public Type getType() { return type; }
    public String getLocationName() { return locationName; }
    public Double getLat() { return lat; }
    public Double getLon() { return lon; }
    public Instant getPlannedAt() { return plannedAt; }
    public Instant getActualAt() { return actualAt; }
    public StopStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }

    public void setMissionId(Long missionId) { this.missionId = missionId; }
    public void setSeq(Integer seq) { this.seq = seq; }
    public void setType(Type type) { this.type = type; }
    public void setLocationName(String locationName) { this.locationName = locationName; }
    public void setLat(Double lat) { this.lat = lat; }
    public void setLon(Double lon) { this.lon = lon; }
    public void setPlannedAt(Instant plannedAt) { this.plannedAt = plannedAt; }
    public void setActualAt(Instant actualAt) { this.actualAt = actualAt; }
    public void setStatus(StopStatus status) { this.status = status; }
}
