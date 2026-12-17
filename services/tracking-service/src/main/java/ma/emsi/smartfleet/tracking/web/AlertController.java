package ma.emsi.smartfleet.tracking.web;

import ma.emsi.smartfleet.tracking.security.CompanyContext;
import ma.emsi.smartfleet.tracking.service.AlertService;
import ma.emsi.smartfleet.tracking.web.dto.AlertResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static ma.emsi.smartfleet.tracking.security.AuthContext.requireAdminOrDispatcher;

/** Consultation et acquittement des alertes de suivi. */
@RestController
@RequestMapping("/api/v1/tracking/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public ResponseEntity<List<AlertResponse>> list(@RequestParam(value = "acknowledged", required = false) Boolean acknowledged) {
        Long companyId = CompanyContext.require();
        List<AlertResponse> responses = alertService.list(companyId, acknowledged).stream()
                .map(this::toResponse)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @PostMapping("/{id}/acknowledge")
    public ResponseEntity<AlertResponse> acknowledge(@PathVariable("id") Long id) {
        requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        return ResponseEntity.ok(toResponse(alertService.acknowledge(companyId, id)));
    }

    private AlertResponse toResponse(ma.emsi.smartfleet.tracking.domain.Alert a) {
        return new AlertResponse(a.getId(), a.getDeviceId(), a.getType(), a.getSeverity(),
                a.getMessage(), a.getTriggeredAt(), a.isAcknowledged(), a.getAcknowledgedAt(),
                a.getPositionId(), a.getZoneId());
    }
}
