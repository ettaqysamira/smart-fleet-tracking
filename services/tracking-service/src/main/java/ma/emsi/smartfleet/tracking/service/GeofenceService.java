package ma.emsi.smartfleet.tracking.service;

import ma.emsi.smartfleet.tracking.domain.AlertSeverity;
import ma.emsi.smartfleet.tracking.domain.AlertType;
import ma.emsi.smartfleet.tracking.domain.Position;
import ma.emsi.smartfleet.tracking.domain.ZoneEvent;
import ma.emsi.smartfleet.tracking.domain.ZoneEventType;
import ma.emsi.smartfleet.tracking.repository.GeoPositionRepository;
import ma.emsi.smartfleet.tracking.repository.ZoneEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

/**
 * Geofencing : compare les zones contenant la position courante et la précédente,
 * génère les événements ENTRY/EXIT et une alerte ZONE_ENTRY à l'entrée.
 */
@Service
public class GeofenceService {

    private final GeoPositionRepository geoPositions;
    private final ZoneEventRepository zoneEvents;
    private final AlertService alertService;

    public GeofenceService(GeoPositionRepository geoPositions,
                           ZoneEventRepository zoneEvents,
                           AlertService alertService) {
        this.geoPositions = geoPositions;
        this.zoneEvents = zoneEvents;
        this.alertService = alertService;
    }

    /** À appeler pour chaque position valide (prev peut être null). */
    @Transactional
    public void evaluate(Position current, Position previous) {
        Long companyId = current.getCompanyId();
        Set<Long> before = previous == null
                ? Set.of()
                : new HashSet<>(geoPositions.zonesContaining(companyId, previous.getLat(), previous.getLon()));
        Set<Long> after = new HashSet<>(geoPositions.zonesContaining(companyId, current.getLat(), current.getLon()));

        for (Long zoneId : after) {
            if (!before.contains(zoneId)) {
                zoneEvents.save(new ZoneEvent(zoneId, companyId, current.getDeviceId(),
                        ZoneEventType.ENTRY, current.getRecordedAt(), current.getId()));
                alertService.create(companyId, current.getDeviceId(), AlertType.ZONE_ENTRY,
                        AlertSeverity.INFO, "Entrée dans la zone " + zoneId,
                        current.getRecordedAt(), current.getId(), zoneId);
            }
        }
        for (Long zoneId : before) {
            if (!after.contains(zoneId)) {
                zoneEvents.save(new ZoneEvent(zoneId, companyId, current.getDeviceId(),
                        ZoneEventType.EXIT, current.getRecordedAt(), current.getId()));
            }
        }
    }
}