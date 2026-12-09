package ma.emsi.smartfleet.fleet.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Conducteur de la flotte. Un conducteur ne peut conduire deux véhicules en même temps (RG1). */
@Entity
@Table(name = "drivers", schema = "fleet")
public class Driver {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(length = 255)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "hire_date")
    private java.time.LocalDate hireDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Driver() {
    }

    public Driver(Long companyId, String firstName, String lastName,
                  String email, String phone, java.time.LocalDate hireDate) {
        this.companyId = companyId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.hireDate = hireDate;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public java.time.LocalDate getHireDate() { return hireDate; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setHireDate(java.time.LocalDate hireDate) { this.hireDate = hireDate; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}