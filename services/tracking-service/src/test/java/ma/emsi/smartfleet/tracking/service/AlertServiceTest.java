package ma.emsi.smartfleet.tracking.service;

import ma.emsi.smartfleet.tracking.domain.Alert;
import ma.emsi.smartfleet.tracking.domain.AlertSeverity;
import ma.emsi.smartfleet.tracking.domain.AlertType;
import ma.emsi.smartfleet.tracking.repository.AlertRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Tests unitaires du service d'alertes (repository mocké). */
class AlertServiceTest {

    private final AlertRepository alerts = mock(AlertRepository.class);
    private final AlertService service = new AlertService(alerts);

    @Test
    void creationEtAcquitement() {
        Alert created = new Alert(1L, "D1", AlertType.SPEEDING, AlertSeverity.WARNING,
                "Excès de vitesse", Instant.parse("2025-06-01T08:00:00Z"), 10L, null);
        when(alerts.save(any(Alert.class))).thenAnswer(inv -> {
            Alert a = inv.getArgument(0);
            a.setId(7L);
            return a;
        });

        Alert alert = service.create(1L, "D1", AlertType.SPEEDING, AlertSeverity.WARNING,
                "Excès de vitesse", Instant.parse("2025-06-01T08:00:00Z"), 10L, null);

        assertThat(alert.getId()).isEqualTo(7L);
        assertThat(alert.isAcknowledged()).isFalse();

        Alert ack = new Alert(7L, "D1", AlertType.SPEEDING, AlertSeverity.WARNING,
                "Excès de vitesse", Instant.parse("2025-06-01T08:00:00Z"), 10L, null);
        ack.acknowledge();
        when(alerts.findById(7L)).thenReturn(java.util.Optional.of(ack));

        Alert result = service.acknowledge(1L, 7L);
        assertThat(result.isAcknowledged()).isTrue();
        assertThat(result.getAcknowledgedAt()).isNotNull();
    }

    @Test
    void filtrageParAcquittement() {
        Alert a1 = new Alert(1L, "D1", AlertType.SPEEDING, AlertSeverity.WARNING, "m", Instant.now(), null, null);
        Alert a2 = new Alert(2L, "D1", AlertType.SIGNAL_LOSS, AlertSeverity.CRITICAL, "m", Instant.now(), null, null);
        a2.acknowledge();
        when(alerts.findByCompanyIdOrderByTriggeredAtDesc(1L)).thenReturn(List.of(a1, a2));

        assertThat(service.list(1L, false)).containsExactly(a1);
        assertThat(service.list(1L, true)).containsExactly(a2);
        assertThat(service.list(1L, null)).hasSize(2);
    }

    @Test
    void alerteRecenteSignalePerteDeSignalDejaConnue() {
        when(alerts.findByDeviceIdAndTypeAndTriggeredAtAfterOrderByTriggeredAtDesc(
                anyString(), any(), any())).thenReturn(List.of(new Alert(1L, "D1",
                AlertType.SIGNAL_LOSS, AlertSeverity.CRITICAL, "m", Instant.now(), null, null)));
        assertThat(service.hasRecentAlert("D1", AlertType.SIGNAL_LOSS, Instant.now().minusSeconds(3600))).isTrue();
    }
}