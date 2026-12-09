package ma.emsi.smartfleet.fleet.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Affectation d'un conducteur à un véhicule sur une période. */
@Entity
@Table(name = "assignments", schema = "fleet")
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "driver_id", nullable = false)
    private Long driverId;

    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at")
    private Instant endAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Assignment() {
    }

    public Assignment(Long companyId, Long driverId, Long vehicleId, Instant startAt, Instant endAt) {
        this.companyId = companyId;
        this.driverId = driverId;
        this.vehicleId = vehicleId;
        this.startAt = startAt;
        this.endAt = endAt;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public Long getDriverId() { return driverId; }
    public Long getVehicleId() { return vehicleId; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public void setStartAt(Instant startAt) { this.startAt = startAt; }
    public void setEndAt(Instant endAt) { this.endAt = endAt; }

    /** L'affectation est-elle encore active à l'instant donné ? */
    public boolean isActiveAt(Instant now) {
        boolean started = !startAt.isAfter(now);
        boolean notEnded = endAt == null || endAt.isAfter(now);
        return started && notEnded;
    }
}