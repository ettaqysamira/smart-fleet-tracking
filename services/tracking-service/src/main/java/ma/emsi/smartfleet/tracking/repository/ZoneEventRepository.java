package ma.emsi.smartfleet.tracking.repository;

import ma.emsi.smartfleet.tracking.domain.ZoneEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Accès aux événements de geofence. */
@Repository
public interface ZoneEventRepository extends JpaRepository<ZoneEvent, Long> {

    List<ZoneEvent> findByDeviceIdOrderByOccurredAtDesc(String deviceId);

    List<ZoneEvent> findByCompanyIdAndOccurredAtBetweenOrderByOccurredAtDesc(Long companyId,
                                                                             java.time.Instant from,
                                                                             java.time.Instant to);
}