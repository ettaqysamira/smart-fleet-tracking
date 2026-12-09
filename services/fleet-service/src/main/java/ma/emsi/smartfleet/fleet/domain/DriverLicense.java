package ma.emsi.smartfleet.fleet.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

/** Permis de conduire d'un conducteur. */
@Entity
@Table(name = "driver_licenses", schema = "fleet")
public class DriverLicense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "driver_id", nullable = false)
    private Long driverId;

    @Column(nullable = false, length = 10)
    private String category;

    @Column(nullable = false, length = 40)
    private String number;

    @Column(name = "issued_at")
    private LocalDate issuedAt;

    @Column(name = "expires_at")
    private LocalDate expiresAt;

    protected DriverLicense() {
    }

    public DriverLicense(Long driverId, String category, String number,
                         LocalDate issuedAt, LocalDate expiresAt) {
        this.driverId = driverId;
        this.category = category;
        this.number = number;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
    }

    public Long getId() { return id; }
    public Long getDriverId() { return driverId; }
    public String getCategory() { return category; }
    public String getNumber() { return number; }
    public LocalDate getIssuedAt() { return issuedAt; }
    public LocalDate getExpiresAt() { return expiresAt; }

    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public void setCategory(String category) { this.category = category; }
    public void setNumber(String number) { this.number = number; }
    public void setIssuedAt(LocalDate issuedAt) { this.issuedAt = issuedAt; }
    public void setExpiresAt(LocalDate expiresAt) { this.expiresAt = expiresAt; }
}