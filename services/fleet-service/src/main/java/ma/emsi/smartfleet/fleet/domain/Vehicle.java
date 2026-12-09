package ma.emsi.smartfleet.fleet.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Véhicule de la flotte (camion). Matricule unique par entreprise. */
@Entity
@Table(name = "vehicles", schema = "fleet")
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "registration", nullable = false, length = 20)
    private String registration;

    @Column(length = 80)
    private String brand;

    @Column(length = 80)
    private String model;

    @Column(name = "year")
    private Integer year;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VehicleStatus status = VehicleStatus.ACTIVE;

    @Column(name = "profile_id")
    private Long profileId;

    @Column(name = "device_id")
    private Long deviceId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Vehicle() {
    }

    public Vehicle(Long companyId, String registration, String brand, String model,
                   Integer year, VehicleStatus status, Long profileId, Long deviceId) {
        this.companyId = companyId;
        this.registration = registration;
        this.brand = brand;
        this.model = model;
        this.year = year;
        this.status = status;
        this.profileId = profileId;
        this.deviceId = deviceId;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getRegistration() { return registration; }
    public String getBrand() { return brand; }
    public String getModel() { return model; }
    public Integer getYear() { return year; }
    public VehicleStatus getStatus() { return status; }
    public Long getProfileId() { return profileId; }
    public Long getDeviceId() { return deviceId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setRegistration(String registration) { this.registration = registration; }
    public void setBrand(String brand) { this.brand = brand; }
    public void setModel(String model) { this.model = model; }
    public void setYear(Integer year) { this.year = year; }
    public void setStatus(VehicleStatus status) { this.status = status; }
    public void setProfileId(Long profileId) { this.profileId = profileId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}