package ma.emsi.smartfleet.fleet.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Dispositif de géolocalisation (GPS physique ou simulateur) associé à un véhicule. */
@Entity
@Table(name = "devices", schema = "fleet")
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 120)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeviceKind kind;

    @Column(length = 80)
    private String serial;

    @Column(name = "vehicle_id")
    private Long vehicleId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Device() {
    }

    public Device(Long companyId, String label, DeviceKind kind, String serial, Long vehicleId) {
        this.companyId = companyId;
        this.label = label;
        this.kind = kind;
        this.serial = serial;
        this.vehicleId = vehicleId;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getLabel() { return label; }
    public DeviceKind getKind() { return kind; }
    public String getSerial() { return serial; }
    public Long getVehicleId() { return vehicleId; }
    public Instant getCreatedAt() { return createdAt; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setLabel(String label) { this.label = label; }
    public void setKind(DeviceKind kind) { this.kind = kind; }
    public void setSerial(String serial) { this.serial = serial; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
}