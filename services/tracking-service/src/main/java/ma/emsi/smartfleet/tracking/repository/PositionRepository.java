package ma.emsi.smartfleet.tracking.repository;

import ma.emsi.smartfleet.tracking.domain.Position;
import ma.emsi.smartfleet.tracking.domain.PositionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Accès aux positions (CRUD JPA + requêtes personnalisées). */
@Repository
public interface PositionRepository extends JpaRepository<Position, Long> {

    List<Position> findByCompanyIdAndDeviceIdAndRecordedAtBetweenOrderByRecordedAtDesc(
            Long companyId, String deviceId, Instant from, Instant to);

    Optional<Position> findTopByCompanyIdAndDeviceIdAndRecordedAtLessThanAndStatusOrderByRecordedAtDesc(
            Long companyId, String deviceId, Instant before, PositionStatus status);

    List<Position> findByCompanyIdAndRecordedAtBetweenOrderByRecordedAtDesc(Long companyId,
                                                                            Instant from, Instant to);

    @Modifying
    @Query("UPDATE Position p SET p.status = :status, p.quarantineReason = :reason WHERE p.id = :id")
    @Transactional
    void quarantine(@Param("id") Long id, @Param("status") PositionStatus status,
                    @Param("reason") String reason);

    boolean existsByCompanyIdAndDeviceIdAndRecordedAtBetween(
            Long companyId, String deviceId, Instant from, Instant to);

    List<Position> findByCompanyIdAndTripIdOrderByRecordedAtAsc(Long companyId, Long tripId);

    List<Position> findByCompanyIdAndStatus(Long companyId, PositionStatus status);
}
