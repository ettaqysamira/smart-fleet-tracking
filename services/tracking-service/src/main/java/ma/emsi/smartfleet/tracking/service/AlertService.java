package ma.emsi.smartfleet.tracking.service;

import ma.emsi.smartfleet.tracking.domain.Alert;
import ma.emsi.smartfleet.tracking.domain.AlertSeverity;
import ma.emsi.smartfleet.tracking.domain.AlertType;
import ma.emsi.smartfleet.tracking.repository.AlertRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Création et acquittement des alertes de suivi. */
@Service
public class AlertService {

    private final AlertRepository alerts;
    private final SimpMessagingTemplate messaging;

    /** Constructeur conservé pour les tests unitaires sans broker WebSocket. */
    public AlertService(AlertRepository alerts) {
        this(alerts, null);
    }

    @Autowired
    public AlertService(AlertRepository alerts, SimpMessagingTemplate messaging) {
        this.alerts = alerts;
        this.messaging = messaging;
    }

    @Transactional
    public Alert create(Long companyId, String deviceId, AlertType type, AlertSeverity severity,
                        String message, Instant triggeredAt, Long positionId, Long zoneId) {
        Alert alert = alerts.save(new Alert(companyId, deviceId, type, severity, message,
                triggeredAt != null ? triggeredAt : Instant.now(), positionId, zoneId));
        if (messaging != null) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("id", alert.getId());
            payload.put("deviceId", alert.getDeviceId());
            payload.put("type", alert.getType());
            payload.put("severity", alert.getSeverity());
            payload.put("message", alert.getMessage());
            payload.put("triggeredAt", alert.getTriggeredAt());
            payload.put("acknowledged", alert.isAcknowledged());
            payload.put("positionId", alert.getPositionId());
            payload.put("zoneId", alert.getZoneId());
            messaging.convertAndSend("/topic/alerts/" + companyId, payload);
        }
        return alert;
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
