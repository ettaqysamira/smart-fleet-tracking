package ma.emsi.smartfleet.tracking.repository;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

/**
 * Requêtes géométriques sur les positions (PostGIS).
 * Lecture seule : last position par device, positions dans un fenêtre, zones contenant un point,
 * suppressions de rétention.
 */
@Repository
public class GeoPositionRepository {

    private static final RowMapper<PositionRow> POSITION_ROW_MAPPER = (rs, rowNum) -> new PositionRow(
            rs.getLong("id"),
            rs.getString("device_id"),
            rs.getLong("company_id"),
            rs.getObject("trip_id", Long.class),
            rs.getDouble("lat"),
            rs.getDouble("lon"),
            rs.getDouble("speed_kmh"),
            rs.getObject("heading", Double.class),
            rs.getTimestamp("recorded_at").toInstant(),
            rs.getString("source"),
            rs.getBoolean("simulated"),
            rs.getString("status"),
            rs.getString("quarantine_reason"),
            rs.getTimestamp("created_at").toInstant()
    );

    private final JdbcTemplate jdbc;

    public GeoPositionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Dernière position valide d'un dispositif (peu importe l'ordre d'arrivée des insertions). */
    public PositionRow lastPosition(Long companyId, String deviceId) {
        try {
            return jdbc.queryForObject(
                    "SELECT * FROM tracking.positions WHERE company_id = ? AND device_id = ? "
                            + "AND status = 'VALID' ORDER BY recorded_at DESC LIMIT 1",
                    POSITION_ROW_MAPPER, companyId, deviceId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    /** Positions d'un device sur une fenêtre temporelle, ordonnées par temps d'enregistrement. */
    public List<PositionRow> positionsInWindow(Long companyId, String deviceId, Instant from, Instant to) {
        return jdbc.query(
                "SELECT * FROM tracking.positions WHERE company_id = ? AND device_id = ? "
                        + "AND status = 'VALID' AND recorded_at >= ? AND recorded_at < ? "
                        + "ORDER BY recorded_at ASC",
                POSITION_ROW_MAPPER, companyId, deviceId, from, to);
    }

    /** Zones d'une entreprise contenant le point (lon, lat) : cercle via ST_DistanceSphere, polygone via ST_Contains. */
    public List<Long> zonesContaining(Long companyId, double lat, double lon) {
        return jdbc.queryForList(
                "SELECT z.id FROM tracking.zones z WHERE z.company_id = ? AND ("
                        + "(z.type = 'CIRCLE' AND z.center_lat IS NOT NULL AND z.radius_m IS NOT NULL "
                        + "AND ST_DistanceSphere(ST_SetSRID(ST_MakePoint(?, ?), 4326), "
                        + "ST_SetSRID(ST_MakePoint(z.center_lon, z.center_lat), 4326)) <= z.radius_m)"
                        + " OR (z.type = 'POLYGON' AND z.polygon_wkt IS NOT NULL "
                        + "AND ST_Contains(ST_GeomFromText(z.polygon_wkt, 4326), "
                        + "ST_SetSRID(ST_MakePoint(?, ?), 4326))))",
                Long.class, companyId, lon, lat, lon, lat);
    }

    /** Nombre de positions à purger (rétention). */
    public int countOlderThan(Long companyId, Instant before) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM tracking.positions WHERE company_id = ? AND recorded_at < ?",
                Integer.class, companyId, before);
    }

    /** Purge des positions anciennes d'une entreprise (rétention configurée). */
    public int deleteOlderThan(Long companyId, Instant before) {
        return jdbc.update(
                "DELETE FROM tracking.positions WHERE company_id = ? AND recorded_at < ?",
                companyId, before);
    }

    /** Purge globale des positions anciennes (toutes entreprises) pour le job de rétention. */
    public int deleteAllOlderThan(Instant before) {
        return jdbc.update("DELETE FROM tracking.positions WHERE recorded_at < ?", before);
    }

    /** Purge globale des quarantaines anciennes. */
    public int deleteQuarantinedOlderThan(Instant before) {
        return jdbc.update("DELETE FROM tracking.positions WHERE status = 'QUARANTINED' AND recorded_at < ?",
                before);
    }

    /** Purge des trajets et arrêts anciens (rétention des métriques dérivées). */
    public int deleteTripsOlderThan(Instant before) {
        return jdbc.update("DELETE FROM tracking.stops WHERE trip_id IN (SELECT id FROM tracking.trips WHERE end_at < ?)", before);
    }

    public void deleteTripsOlderThanDirect(Instant before) {
        jdbc.update("DELETE FROM tracking.trips WHERE end_at < ?", before);
    }

    /** Renseigne la colonne géométrique PostGIS (après insertion JPA). */
    public void updateGeom(Long id, double lon, double lat) {
        jdbc.update("UPDATE tracking.positions SET geom = ST_SetSRID(ST_MakePoint(?, ?), 4326) WHERE id = ?",
                lon, lat, id);
    }

    /** Renseigne la colonne géométrique PostGIS d'un point géographique nommé. */
    public void updatePointGeom(Long id, double lon, double lat) {
        jdbc.update("UPDATE tracking.points SET geom = ST_SetSRID(ST_MakePoint(?, ?), 4326) WHERE id = ?",
                lon, lat, id);
    }

    /** Points nommés d'une entreprise contenant la position (lon, lat), du plus proche au plus éloigné. */
    public List<Long> pointsContaining(Long companyId, double lat, double lon) {
        return jdbc.queryForList(
                "SELECT p.id FROM tracking.points p WHERE p.company_id = ? "
                        + "AND ST_DistanceSphere(ST_SetSRID(ST_MakePoint(?, ?), 4326), "
                        + "ST_SetSRID(ST_MakePoint(p.lon, p.lat), 4326)) <= p.radius_m "
                        + "ORDER BY ST_DistanceSphere(ST_SetSRID(ST_MakePoint(?, ?), 4326), "
                        + "ST_SetSRID(ST_MakePoint(p.lon, p.lat), 4326)) ASC",
                Long.class, companyId, lon, lat, lon, lat);
    }

    /**
     * Dispositifs en perte de signal : dernière position valide plus ancienne que le seuil.
     * Renvoie device_id, company_id, dernière position horodatée.
     */
    public List<StaleDeviceRow> staleDevices(int signalLossMinutes) {
        return jdbc.query(
                "SELECT p.device_id, p.company_id, MAX(p.recorded_at) AS last_at "
                        + "FROM tracking.positions p "
                        + "WHERE p.status = 'VALID' "
                        + "GROUP BY p.device_id, p.company_id "
                        + "HAVING MAX(p.recorded_at) < now() - (? * interval '1 minute')",
                (rs, rowNum) -> new StaleDeviceRow(
                        rs.getString("device_id"),
                        rs.getLong("company_id"),
                        rs.getTimestamp("last_at").toInstant()),
                signalLossMinutes);
    }

    public record StaleDeviceRow(String deviceId, Long companyId, Instant lastAt) {
    }

    public record PositionRow(Long id, String deviceId, Long companyId, Long tripId, Double lat, Double lon,
                              Double speedKmh, Double heading, Instant recordedAt,
                              String source, boolean simulated, String status,
                              String quarantineReason, Instant createdAt) {
    }
}
