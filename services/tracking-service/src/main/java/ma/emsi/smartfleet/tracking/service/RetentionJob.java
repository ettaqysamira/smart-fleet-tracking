package ma.emsi.smartfleet.tracking.service;

import ma.emsi.smartfleet.tracking.repository.GeoPositionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Rétention des données de tracking : purge des positions anciennes et des quarantaines.
 * Les trajets et arrêts dérivés sont purgés sur la même fenêtre.
 */
@Service
public class RetentionJob {

    private final GeoPositionRepository geoPositions;

    @Value("${tracking.retention.days:90}")
    private int retentionDays;

    @Value("${tracking.retention.quarantined-days:7}")
    private int quarantinedDays;

    public RetentionJob(GeoPositionRepository geoPositions) {
        this.geoPositions = geoPositions;
    }

    /** Exécution quotidienne à 02h00 (heure du conteneur). */
    @Scheduled(cron = "0 0 2 * * *")
    public void purge() {
        Instant cutoff = Instant.now().minusSeconds(retentionDays * 86400L);
        Instant quarantineCutoff = Instant.now().minusSeconds(quarantinedDays * 86400L);

        geoPositions.deleteAllOlderThan(cutoff);
        geoPositions.deleteQuarantinedOlderThan(quarantineCutoff);
        geoPositions.deleteTripsOlderThanDirect(cutoff);
    }
}