package ma.emsi.smartfleet.tracking.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Classe d'association Trajet * — * Point portant l'heure de passage. */
@Entity
@Table(name = "passages", schema = "tracking",
        indexes = {
                @Index(columnList = "trip_id, passed_at"),
                @Index(columnList = "point_id, passed_at")
        })
public class Passage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "trip_id", nullable = false)
    private Long tripId;

    @Column(name = "point_id", nullable = false)
    private Long pointId;

    @Column(name = "passed_at", nullable = false)
    private Instant passedAt;

    protected Passage() {
    }

    public Passage(Long companyId, Long tripId, Long pointId, Instant passedAt) {
        this.companyId = companyId;
        this.tripId = tripId;
        this.pointId = pointId;
        this.passedAt = passedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public Long getTripId() {
        return tripId;
    }

    public Long getPointId() {
        return pointId;
    }

    public Instant getPassedAt() {
        return passedAt;
    }
}
