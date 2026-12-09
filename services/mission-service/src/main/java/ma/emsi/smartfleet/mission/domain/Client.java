package ma.emsi.smartfleet.mission.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Client donneur d'ordre d'une entreprise. */
@Entity
@Table(name = "clients", schema = "mission")
public class Client {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 255)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Client() {
    }

    public Client(Long companyId, String name, String email, String phone) {
        this.companyId = companyId;
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public Instant getCreatedAt() { return createdAt; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setName(String name) { this.name = name; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
