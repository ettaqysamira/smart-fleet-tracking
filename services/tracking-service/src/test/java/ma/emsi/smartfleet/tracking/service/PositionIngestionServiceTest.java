package ma.emsi.smartfleet.tracking.service;

import ma.emsi.smartfleet.tracking.domain.AlertType;
import ma.emsi.smartfleet.tracking.domain.Position;
import ma.emsi.smartfleet.tracking.domain.PositionStatus;
import ma.emsi.smartfleet.tracking.exception.InvalidPositionException;
import ma.emsi.smartfleet.tracking.repository.GeoPositionRepository;
import ma.emsi.smartfleet.tracking.repository.PositionRepository;
import ma.emsi.smartfleet.tracking.repository.StopRepository;
import ma.emsi.smartfleet.tracking.repository.TripRepository;
import ma.emsi.smartfleet.tracking.web.dto.PositionRequest;
import ma.emsi.smartfleet.tracking.web.dto.PositionResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Tests unitaires de l'ingestion (repositories mockés). */
class PositionIngestionServiceTest {

    private final PositionRepository positions = mock(PositionRepository.class);
    private final TripRepository trips = mock(TripRepository.class);
    private final StopRepository stops = mock(StopRepository.class);
    private final GeoPositionRepository geo = mock(GeoPositionRepository.class);
    private final GeofenceService geofence = mock(GeofenceService.class);
    private final AlertService alerts = mock(AlertService.class);
    private final org.springframework.amqp.rabbit.core.RabbitTemplate rabbit = mock(org.springframework.amqp.rabbit.core.RabbitTemplate.class);
    private final org.springframework.messaging.simp.SimpMessagingTemplate messaging = mock(org.springframework.messaging.simp.SimpMessagingTemplate.class);

    private PositionService service() {
        return new PositionService(positions, trips, stops, geo, geofence, alerts, rabbit, messaging);
    }

    private PositionRequest valid() {
        return new PositionRequest("D1", 33.6285, -7.6050, 40.0, 90.0,
                Instant.parse("2025-06-01T08:00:00Z"), "gps", false);
    }

    @Test
    void positionValideIngereeEtDiffusee() {
        when(positions.existsByDeviceIdAndRecordedAtBetween(anyString(), any(), any())).thenReturn(false);
        when(positions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(trips.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(stops.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(geo.zonesContaining(anyLong(), anyDouble(), anyDouble())).thenReturn(List.of());

        PositionResponse res = service().ingest(valid(), 1L);

        assertThat(res.status()).isEqualTo(PositionStatus.VALID);
        assertThat(res.quarantineReason()).isNull();
        verify(positions).save(any());
        verify(geo).updateGeom(any(), anyDouble(), anyDouble());
        verify(messaging).convertAndSend("/topic/positions/1", anyMap());
        verify(rabbit).convertAndSend("tracking.events", "position.accepted", anyMap());
        verify(trips, atLeastOnce()).save(any());
        verify(alerts, never()).create(anyLong(), anyString(), eq(AlertType.SPEEDING), any(), anyString(), any(), any(), any());
    }

    @Test
    void vitesseAberranteQuarantaineSansDiffusion() {
        PositionRequest req = new PositionRequest("D1", 33.6285, -7.6050, 250.0, 90.0,
                Instant.parse("2025-06-01T08:00:00Z"), "gps", false);
        when(positions.existsByDeviceIdAndRecordedAtBetween(anyString(), any(), any())).thenReturn(false);
        when(positions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(trips.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(stops.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);

        PositionResponse res = service().ingest(req, 1L);

        assertThat(res.status()).isEqualTo(PositionStatus.QUARANTINED);
        assertThat(res.quarantineReason()).contains("aberrant");
        verify(messaging, never()).convertAndSend(anyString(), any());
        verify(rabbit, never()).convertAndSend(anyString(), anyString(), any());
    }

    @Test
    void doublonQuarantaine() {
        PositionRequest req = valid();
        when(positions.existsByDeviceIdAndRecordedAtBetween("D1",
                req.recordedAt().minusSeconds(1), req.recordedAt().plusSeconds(1))).thenReturn(true);
        when(positions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(trips.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(stops.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);

        PositionResponse res = service().ingest(req, 1L);

        assertThat(res.status()).isEqualTo(PositionStatus.QUARANTINED);
        assertThat(res.quarantineReason()).contains("Doublon");
    }

    @Test
    void timestampFuturRefuse() {
        PositionRequest req = new PositionRequest("D1", 33.6285, -7.6050, 40.0, 90.0,
                Instant.now().plusSeconds(600), "gps", false);

        assertThatThrownBy(() -> service().ingest(req, 1L))
                .isInstanceOf(InvalidPositionException.class);
    }

    @Test
    void coordonneesHorsBornesRefuse() {
        PositionRequest req = new PositionRequest("D1", 91.0, -7.6050, 40.0, 90.0,
                Instant.parse("2025-06-01T08:00:00Z"), "gps", false);

        assertThatThrownBy(() -> service().ingest(req, 1L))
                .isInstanceOf(InvalidPositionException.class);
    }

    @Test
    void excesDeVitesseGenereAlerte() {
        PositionRequest req = new PositionRequest("D1", 33.6285, -7.6050, 110.0, 90.0,
                Instant.parse("2025-06-01T08:00:00Z"), "gps", false);
        when(positions.existsByDeviceIdAndRecordedAtBetween(anyString(), any(), any())).thenReturn(false);
        when(positions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(trips.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(stops.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(geo.zonesContaining(anyLong(), anyDouble(), anyDouble())).thenReturn(List.of());

        service().ingest(req, 1L);

        ArgumentCaptor<String> cap = ArgumentCaptor.forClass(String.class);
        verify(alerts).create(eq(1L), eq("D1"), eq(AlertType.SPEEDING), any(),
                cap.capture(), any(), any(), any());
        assertThat(cap.getValue()).contains("110");
    }

    @Test
    void horsOrdreNeCorromptPasLaDernierePosition() {
        // Deux insertions hors ordre : la requête "dernière position" doit renvoyer
        // celle au timestamp le plus récent, indépendamment de l'ordre d'arrivée.
        Instant t1 = Instant.parse("2025-06-01T08:00:00Z");
        Instant t2 = Instant.parse("2025-06-01T08:10:00Z");
        when(positions.existsByDeviceIdAndRecordedAtBetween(anyString(), any(), any())).thenReturn(false);
        when(positions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(trips.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(stops.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(geo.zonesContaining(anyLong(), anyDouble(), anyDouble())).thenReturn(List.of());

        service().ingest(new PositionRequest("D1", 33.6, -7.6, 40.0, 90.0, t2, "gps", false), 1L);
        service().ingest(new PositionRequest("D1", 33.7, -7.7, 50.0, 100.0, t1, "gps", false), 1L);

        // previousPosition(t2+) doit renvoyer la position à t2 (la plus récente),
        // même si t1 est arrivée après.
        Position prev = service().previousPosition("D1", t2.plusSeconds(1));
        assertThat(prev.getRecordedAt()).isEqualTo(t2);
        assertThat(prev.getLat()).isEqualTo(33.6);
    }

    @Test
    void simulateurEtiquetteSimule() {
        PositionRequest req = new PositionRequest("SIM-1", 33.6285, -7.6050, 45.0, 90.0,
                Instant.parse("2025-06-01T08:00:00Z"), "simulateur", true);
        when(positions.existsByDeviceIdAndRecordedAtBetween(anyString(), any(), any())).thenReturn(false);
        when(positions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(trips.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(stops.findFirstByDeviceIdAndEndAtIsNullOrderByStartAtDesc(anyString())).thenReturn(null);
        when(geo.zonesContaining(anyLong(), anyDouble(), anyDouble())).thenReturn(List.of());

        service().ingest(req, 1L);

        ArgumentCaptor<Position> cap = ArgumentCaptor.forClass(Position.class);
        verify(positions).save(cap.capture());
        assertThat(cap.getValue().isSimulated()).isTrue();
        assertThat(cap.getValue().getSource()).isEqualTo("simulateur");
    }
}