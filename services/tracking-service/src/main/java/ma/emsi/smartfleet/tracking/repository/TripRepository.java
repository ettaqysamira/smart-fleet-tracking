package ma.emsi.smartfleet.tracking.repository;

import ma.emsi.smartfleet.tracking.domain.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Accès aux trajets. */
@Repository
public interface TripRepository extends JpaRepository<Trip, Long> {

    List<Trip> findByCompanyIdAndDeviceIdOrderByStartAtDesc(Long companyId, String deviceId);

    List<Trip> findByCompanyIdAndStartAtBetweenOrderByStartAtDesc(Long companyId,
                                                                  Instant from, Instant to);

    Optional<Trip> findFirstByCompanyIdAndDeviceIdAndEndAtIsNullOrderByStartAtDesc(
            Long companyId, String deviceId);
}
