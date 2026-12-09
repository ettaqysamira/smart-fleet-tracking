package ma.emsi.smartfleet.tracking.service;

import ma.emsi.smartfleet.tracking.domain.AlertSeverity;
import ma.emsi.smartfleet.tracking.domain.AlertType;
import ma.emsi.smartfleet.tracking.repository.GeoPositionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Détecte les dispositifs sans position depuis le seuil configuré (perte de signal).
 * Génère une alerte SIGNAL_LOSS par dispositif et par heure au plus, pour éviter le spam.
 */
@Service
public class SignalLossWatcher {

    private final GeoPositionRepository geoPositions;
    private final AlertService alertService;

    @Value("${tracking.alerts.signal-loss-minutes:10}")
    private int signalLossMinutes;

    public SignalLossWatcher(GeoPositionRepository geoPositions, AlertService alertService) {
        this.geoPositions = geoPositions;
        this.alertService = alertService;
    }

    @Scheduled(fixedDelayString = "${tracking.signal-loss-watch-delay-ms:60000}")
    public void check() {
        Instant cutoff = Instant.now().minusSeconds(signalLossMinutes * 60L);
        for (GeoPositionRepository.StaleDeviceRow stale : geoPositions.staleDevices(signalLossMinutes)) {
            if (!alertService.hasRecentAlert(stale.deviceId(), AlertType.SIGNAL_LOSS,
                    Instant.now().minusSeconds(3600))) {
                alertService.create(stale.companyId(), stale.deviceId(), AlertType.SIGNAL_LOSS,
                        AlertSeverity.CRITICAL,
                        "Perte de signal : aucune position depuis " + signalLossMinutes + " min",
                        cutoff, null, null);
            }
        }
    }
}