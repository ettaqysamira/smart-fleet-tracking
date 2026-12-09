package ma.emsi.smartfleet.mission.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Preuve de livraison : signature, photo (MinIO), horodatage, position. */
@Entity
@Table(name = "proofs_of_delivery", schema = "mission")
public class ProofOfDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mission_id", nullable = false)
    private Long missionId;

    @Column(name = "signature_name", length = 120)
    private String signatureName;

    @Column(name = "signature_data", length = 4000) // base64 de la signature
    private String signatureData;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "signed_at")
    private Instant signedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "lat")
    private Double lat;

    @Column(name = "lon")
    private Double lon;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected ProofOfDelivery() {
    }

    public ProofOfDelivery(Long missionId, String signatureName, String signatureData,
                           String photoUrl, Instant signedAt, Instant deliveredAt,
                           Double lat, Double lon) {
        this.missionId = missionId;
        this.signatureName = signatureName;
        this.signatureData = signatureData;
        this.photoUrl = photoUrl;
        this.signedAt = signedAt;
        this.deliveredAt = deliveredAt;
        this.lat = lat;
        this.lon = lon;
    }

    public Long getId() { return id; }
    public Long getMissionId() { return missionId; }
    public String getSignatureName() { return signatureName; }
    public String getSignatureData() { return signatureData; }
    public String getPhotoUrl() { return photoUrl; }
    public Instant getSignedAt() { return signedAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public Double getLat() { return lat; }
    public Double getLon() { return lon; }
    public Instant getCreatedAt() { return createdAt; }

    public void setId(Long id) { this.id = id; }
    public void setMissionId(Long missionId) { this.missionId = missionId; }
    public void setSignatureName(String signatureName) { this.signatureName = signatureName; }
    public void setSignatureData(String signatureData) { this.signatureData = signatureData; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public void setSignedAt(Instant signedAt) { this.signedAt = signedAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }
    public void setLat(Double lat) { this.lat = lat; }
    public void setLon(Double lon) { this.lon = lon; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
