package ma.emsi.smartfleet.tracking.repository;

import ma.emsi.smartfleet.tracking.domain.Stop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Accès aux arrêts. */
@Repository
public interface StopRepository extends JpaRepository<Stop, Long> {

    List<Stop> findByCompanyIdAndDeviceIdOrderByStartAtDesc(Long companyId, String deviceId);

    List<Stop> findByCompanyIdAndStartAtBetweenOrderByStartAtDesc(Long companyId,
                                                                  Instant from, Instant to);

    Optional<Stop> findFirstByCompanyIdAndDeviceIdAndEndAtIsNullOrderByStartAtDesc(
            Long companyId, String deviceId);
}
