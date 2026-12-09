package ma.emsi.smartfleet.tracking.repository;

import ma.emsi.smartfleet.tracking.domain.Alert;
import ma.emsi.smartfleet.tracking.domain.AlertType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/** Accès aux alertes. */
@Repository
public interface AlertRepository extends JpaRepository<Alert, Long> {

    List<Alert> findByCompanyIdOrderByTriggeredAtDesc(Long companyId);

    List<Alert> findByDeviceIdAndTypeAndTriggeredAtAfterOrderByTriggeredAtDesc(
            String deviceId, AlertType type, Instant after);
}