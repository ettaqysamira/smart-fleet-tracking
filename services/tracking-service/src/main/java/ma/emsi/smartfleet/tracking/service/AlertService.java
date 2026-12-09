package ma.emsi.smartfleet.tracking.service;

import ma.emsi.smartfleet.tracking.domain.Alert;
import ma.emsi.smartfleet.tracking.domain.AlertSeverity;
import ma.emsi.smartfleet.tracking.domain.AlertType;
import ma.emsi.smartfleet.tracking.repository.AlertRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Création et acquittement des alertes de suivi. */
@Service
public class AlertService {

    private final AlertRepository alerts;

    public AlertService(AlertRepository alerts) {
        this.alerts = alerts;
    }

    @Transactional
    public Alert create(Long companyId, String deviceId, AlertType type, AlertSeverity severity,
                        String message, Instant triggeredAt, Long positionId, Long zoneId) {
        return alerts.save(new Alert(companyId, deviceId, type, severity, message,
                triggeredAt != null ? triggeredAt : Instant.now(), positionId, zoneId));
    }

    @Transactional(readOnly = true)
    public List<Alert> list(Long companyId, Boolean acknowledged) {
        List<Alert> all = alerts.findByCompanyIdOrderByTriggeredAtDesc(companyId);
        if (acknowledged == null) {
            return all;
        }
        return all.stream().filter(a -> a.isAcknowledged() == acknowledged).toList();
    }

    @Transactional
    public Alert acknowledge(Long companyId, Long alertId) {
        Alert alert = alerts.findById(alertId)
                .filter(a -> a.getCompanyId().equals(companyId))
                .orElseThrow(() -> new IllegalArgumentException("Alerte introuvable"));
        alert.acknowledge();
        return alerts.save(alert);
    }

    @Transactional(readOnly = true)
    public boolean hasRecentAlert(String deviceId, AlertType type, Instant after) {
        return !alerts.findByDeviceIdAndTypeAndTriggeredAtAfterOrderByTriggeredAtDesc(deviceId, type, after)
                .isEmpty();
    }
}