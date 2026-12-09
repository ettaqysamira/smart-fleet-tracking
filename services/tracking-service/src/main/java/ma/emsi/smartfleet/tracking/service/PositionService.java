package ma.emsi.smartfleet.tracking.service;

import ma.emsi.smartfleet.tracking.domain.AlertSeverity;
import ma.emsi.smartfleet.tracking.domain.AlertType;
import ma.emsi.smartfleet.tracking.domain.Position;
import ma.emsi.smartfleet.tracking.domain.PositionStatus;
import ma.emsi.smartfleet.tracking.domain.Stop;
import ma.emsi.smartfleet.tracking.domain.Trip;
import ma.emsi.smartfleet.tracking.exception.InvalidPositionException;
import ma.emsi.smartfleet.tracking.exception.NotFoundException;
import ma.emsi.smartfleet.tracking.repository.GeoPositionRepository;
import ma.emsi.smartfleet.tracking.repository.PositionRepository;
import ma.emsi.smartfleet.tracking.repository.StopRepository;
import ma.emsi.smartfleet.tracking.repository.TripRepository;
import ma.emsi.smartfleet.tracking.web.dto.PositionRequest;
import ma.emsi.smartfleet.tracking.web.dto.PositionResponse;
import ma.emsi.smartfleet.tracking.web.dto.TripResponse;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Ingestion des positions GPS : validation, quarantaine (aberrantes / dupliquées),
 * gestion hors-ordre sans corruption de la dernière position, segmentation en trajets
 * et arrêts, alertes d'excès de vitesse, diffusion WebSocket/STOMP et événement RabbitMQ.
 */
@Service
public class PositionService {

    private static final double MAX_SPEED_KMH = 200.0; // au-delà : position aberrante (quarantaine)

    private final PositionRepository positions;
    private final TripRepository trips;
    private final StopRepository stops;
    private final GeoPositionRepository geoPositions;
    private final GeofenceService geofence;
    private final AlertService alerts;
    private final RabbitTemplate rabbit;
    private final SimpMessagingTemplate messaging;

    @Value("${tracking.trip.gap-minutes:30}")
    private int tripGapMinutes;

    @Value("${tracking.stop.max-speed-kmh:2}")
    private double stopMaxSpeedKmh;

    @Value("${tracking.stop.radius-meters:60}")
    private int stopRadiusMeters;

    @Value("${tracking.stop.min-duration-minutes:5}")
    private int stopMinDurationMinutes;

    @Value("${tracking.alerts.prolonged-stop-minutes:45}")
    private int prolongedStopMinutes;

    @Value("${tracking.alerts.speeding-threshold-kmh:90}")
    private double speedingThresholdKmh;

    public PositionService(PositionRepository positions,
                           TripRepository trips,
                           StopRepository stops,
                           GeoPositionRepository geoPositions,
                           GeofenceService geofence,
                           AlertService alerts,
                           RabbitTemplate rabbit,
                           SimpMessagingTemplate messaging) {
        this.positions = positions;
        this.trips = trips;
        this.stops = stops;
        this.geoPositions = geoPositions;
        this.geofence = geofence;
        this.alerts = alerts;
        this.rabbit = rabbit;
        this.messaging = messaging;
    }

    /** Entrée unique d'ingestion. Le contrôleur traduit le statut en 201 (valide) ou 202 (quarantinée). */
    @Transactional
    public PositionResponse ingest(PositionRequest req, Long companyId) {
        Instant now = Instant.now();
        Instant t = req.recordedAt();

        if (req.deviceId() == null || req.deviceId().isBlank()) {
            throw new InvalidPositionException("deviceId requis");
        }
        if (req.lat() == null || req.lon() == null) {
            throw new InvalidPositionException("lat et lon requises");
        }
        if (Math.abs(req.lat()) > 90 || Math.abs(req.lon()) > 180) {
            throw new InvalidPositionException("Coordonnées hors bornes WGS84");
        }
        if (req.speedKmh() == null || req.speedKmh() < 0) {
            throw new InvalidPositionException("Vitesse invalide");
        }
        if (req.heading() != null && (req.heading() < 0 || req.heading() >= 360)) {
            throw new InvalidPositionException("Cap invalide (0-359)");
        }
        if (t == null) {
            throw new InvalidPositionException("Timestamp requis");
        }
        if (t.isAfter(now.plusSeconds(300))) {
            throw new InvalidPositionException("Timestamp dans le futur");
        }

        boolean simulated = Boolean.TRUE.equals(req.simulated());
        String source = req.source() != null ? req.source() : (simulated ? "simulateur" : "gps");

        PositionStatus status = PositionStatus.VALID;
        String reason = null;

        // Aberrance : vitesse incohérente pour un poids lourd.
        if (req.speedKmh() > MAX_SPEED_KMH) {
            status = PositionStatus.QUARANTINED;
            reason = "Vitesse aberrante (> " + MAX_SPEED_KMH + " km/h)";
        }
        // Doublon : même dispositif, même seconde d'enregistrement.
        else if (positions.existsByDeviceIdAndRecordedAtBetween(
                req.deviceId(), t.minusSeconds(1), t.plusSeconds(1))) {
            status = PositionStatus.QUARANTINED;
            reason = "Doublon (même deviceId et timestamp)";
        }

        Position p = new Position(req.deviceId(), companyId, req.lat(), req.lon(),
                req.speedKmh(), req.heading(), t, source, simulated, status, reason);
        p = positions.save(p);
        geoPositions.updateGeom(p.getId(), req.lon(), req.lat());

        PositionResponse response = new PositionResponse(p.getId(), req.deviceId(),
                companyId, t, status, reason);

        if (status == PositionStatus.VALID) {
            segment(t, req.deviceId(), req.lat(), req.lon(), req.speedKmh(), companyId);
            detectStop(t, req.deviceId(), req.lat(), req.lon(), req.speedKmh(), companyId);
            geofence.evaluate(p, previousPosition(req.deviceId(), t));
            if (req.speedKmh() > speedingThresholdKmh) {
                AlertSeverity sev = req.speedKmh() > speedingThresholdKmh * 1.2
                        ? AlertSeverity.CRITICAL : AlertSeverity.WARNING;
                alerts.create(companyId, req.deviceId(), AlertType.SPEEDING, sev,
                        "Excès de vitesse : " + Math.round(req.speedKmh()) + " km/h (seuil "
                                + speedingThresholdKmh + " km/h)", t, p.getId(), null);
            }

            Map<String, Object> broadcast = new LinkedHashMap<>();
            broadcast.put("deviceId", req.deviceId());
            broadcast.put("companyId", companyId);
            broadcast.put("lat", req.lat());
            broadcast.put("lon", req.lon());
            broadcast.put("speedKmh", req.speedKmh());
            broadcast.put("heading", req.heading());
            broadcast.put("recordedAt", t);
            broadcast.put("simulated", simulated);
            broadcast.put("source", source);
            messaging.convertAndSend("/topic/positions/" + companyId, broadcast);

            Map<String, Object> event = new LinkedHashMap<>(broadcast);
            event.put("positionId", p.getId());
            event.put("status", status);
            rabbit.convertAndSend("tracking.events", "position.accepted", event);
        }

        return response;
    }

    public List<PositionResponse> positionsInWindow(Long companyId, String deviceId,
                                                    Instant from, Instant to) {
        return positions.findByCompanyIdAndRecordedAtBetweenOrderByRecordedAtDesc(
                        companyId, from, to).stream()
                .filter(p -> deviceId == null || p.getDeviceId().equals(deviceId))
                .map(p -> new PositionResponse(p.getId(), p.getDeviceId(), p.getCompanyId(),
                        p.getRecordedAt(), p.getStatus(), p.getQuarantineReason()))
                .collect(Collectors.toList());
    }

    public List<TripResponse> tripsInWindow(Long companyId, Instant from, Instant to) {
        return trips.findByCompanyIdAndStartAtBetweenOrderByStartAtDesc(companyId, from, to).stream()
                .map(this::toTripResponse).collect(Collectors.toList());
    }

    public TripResponse trip(Long companyId, Long id) {
        Trip t = trips.findById(id)
                .filter(tr -> tr.getCompanyId().equals(companyId))
                .orElseThrow(() -> new NotFoundException("Trajet introuvable"));
        return toTripResponse(t);
    }

    private TripResponse toTripResponse(Trip t) {
        return new TripResponse(t.getId(), t.getCompanyId(), t.getDeviceId(),
                t.getStartAt(), t.getEndAt(), t.getDistanceM(), t.getDurationS(), t.getAvgSpeedKmh());
    }

    /** Dernière position valide d'un dispositif avant un instant donné (hors-ordre sans corruption). */
    public Position previousPosition(String deviceId, Instant before) {
        return positions.findTopByDeviceIdAndRecordedAtLessThanAndStatusOrderByRecordedAtDesc(
                deviceId, before, PositionStatus.VALID).orElse(null);
    }

    private void segment(Instant t, String deviceId, double lat, double lon, double speedKmh, Long companyId) {
        Position prev = previousPosition(deviceId, t);
        Trip openTrip = trips.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(deviceId)
                .orElse(null);

        if (prev == null || gapMinutes(prev.getRecordedAt(), t) > tripGapMinutes) {
            // Nouveau trajet : ferme l'éventuel trajet ouvert sur la position précédente.
            if (openTrip != null) {
                closeTrip(openTrip, prev.getRecordedAt());
            }
            trips.save(new Trip(companyId, deviceId, t, t));
        } else if (openTrip != null && !openTrip.getStartAt().isAfter(t)) {
            // Prolongation du trajet ouvert (positions en ordre d'arrivée).
            // Hors ordre strict : stockée, mais les métriques du trajet ne sont pas recomputées (documenté).
            Double dist = haversineMeters(prev.getLat(), prev.getLon(), lat, lon);
            Long duration = Duration.between(openTrip.getStartAt(), t).getSeconds();
            openTrip.setEndAt(t);
            openTrip.setDistanceM((openTrip.getDistanceM() == null ? 0.0 : openTrip.getDistanceM()) + dist);
            openTrip.setDurationS(duration);
            openTrip.setAvgSpeedKmh(duration > 0
                    ? openTrip.getDistanceM() / 1000.0 / (duration / 3600.0)
                    : 0.0);
            trips.save(openTrip);
        }
    }

    private void closeTrip(Trip trip, Instant endAt) {
        trip.setEndAt(endAt);
        trip.setDurationS(Duration.between(trip.getStartAt(), endAt).getSeconds());
        trip.setAvgSpeedKmh(trip.getDurationS() > 0
                ? trip.getDistanceM() / 1000.0 / (trip.getDurationS() / 3600.0)
                : 0.0);
        trips.save(trip);
    }

    private void detectStop(Instant t, String deviceId, double lat, double lon, double speedKmh, Long companyId) {
        boolean moving = speedKmh > stopMaxSpeedKmh;
        Stop openStop = stops.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(deviceId)
                .orElse(null);

        if (moving) {
            if (openStop != null) {
                Position prev = previousPosition(deviceId, t);
                closeStop(openStop, prev == null ? t : prev.getRecordedAt());
            }
        } else {
            if (openStop == null) {
                Stop stop = new Stop(null, companyId, deviceId, t);
                stop.setLat(lat);
                stop.setLon(lon);
                stops.save(stop);
            } else if (distanceMeters(openStop.getLat(), openStop.getLon(), lat, lon) > stopRadiusMeters) {
                Position prev = previousPosition(deviceId, t);
                closeStop(openStop, prev == null ? t : prev.getRecordedAt());
            } else {
                openStop.setEndAt(t);
                openStop.setDurationS(Duration.between(openStop.getStartAt(), t).getSeconds());
                stops.save(openStop);
            }
        }
    }

    private void closeStop(Stop stop, Instant endAt) {
        stop.setEndAt(endAt);
        stop.setDurationS(Duration.between(stop.getStartAt(), endAt).getSeconds());
        if (stop.getDurationS() >= (long) prolongedStopMinutes * 60) {
            alerts.create(stop.getCompanyId(), stop.getDeviceId(), AlertType.PROLONGED_STOP,
                    AlertSeverity.WARNING,
                    "Arrêt prolongé : " + (stop.getDurationS() / 60) + " min (seuil "
                            + prolongedStopMinutes + " min)",
                    endAt, null, null);
        }
        stops.save(stop);
    }

    private static long gapMinutes(Instant from, Instant to) {
        return Duration.between(from, to).toMinutes();
    }

    /** Distance haversine (mètres) entre deux points WGS84. */
    private static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6_371_000.0;
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dPhi = Math.toRadians(lat2 - lat1);
        double dLambda = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dPhi / 2) * Math.sin(dPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2) * Math.sin(dLambda / 2) * Math.sin(dLambda / 2);
        return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static double distanceMeters(Double lat1, Double lon1, double lat2, double lon2) {
        if (lat1 == null || lon1 == null) {
            return Double.MAX_VALUE;
        }
        return haversineMeters(lat1, lon1, lat2, lon2);
    }
}
