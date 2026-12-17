package ma.emsi.smartfleet.tracking.web;

import ma.emsi.smartfleet.tracking.domain.PositionStatus;
import ma.emsi.smartfleet.tracking.security.CompanyContext;
import ma.emsi.smartfleet.tracking.service.PositionService;
import ma.emsi.smartfleet.tracking.web.dto.LatestPositionResponse;
import ma.emsi.smartfleet.tracking.web.dto.PassageResponse;
import ma.emsi.smartfleet.tracking.web.dto.PositionRequest;
import ma.emsi.smartfleet.tracking.web.dto.PositionResponse;
import ma.emsi.smartfleet.tracking.web.dto.TripResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/** Ingestion et lecture des positions, trajets et dernières positions connues. */
@RestController
@RequestMapping("/api/v1/tracking")
@Validated
public class PositionController {

    private final PositionService positionService;

    public PositionController(PositionService positionService) {
        this.positionService = positionService;
    }

    @PostMapping("/positions")
    public ResponseEntity<PositionResponse> ingest(@RequestBody @Validated PositionRequest req) {
        Long companyId = CompanyContext.require();
        PositionResponse response = positionService.ingest(req, companyId);
        HttpStatus status = response.status() == PositionStatus.VALID
                ? HttpStatus.CREATED : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/devices/{deviceId}/latest")
    public ResponseEntity<LatestPositionResponse> latest(@PathVariable("deviceId") String deviceId) {
        Long companyId = CompanyContext.require();
        var p = positionService.previousPosition(companyId, deviceId, Instant.now().plusSeconds(60));
        if (p == null || !p.getCompanyId().equals(companyId)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(new LatestPositionResponse(
                p.getDeviceId(), p.getLat(), p.getLon(), p.getSpeedKmh(), p.getHeading(),
                p.getRecordedAt(), p.isSimulated(), p.getSource(), p.getTripId()));
    }

    @GetMapping("/devices/{deviceId}/positions")
    public ResponseEntity<List<PositionResponse>> positions(@PathVariable("deviceId") String deviceId,
                                                            @RequestParam("from") Instant from,
                                                            @RequestParam("to") Instant to) {
        Long companyId = CompanyContext.require();
        return ResponseEntity.ok(positionService.positionsInWindow(companyId, deviceId, from, to));
    }

    @GetMapping("/trips")
    public ResponseEntity<List<TripResponse>> trips(@RequestParam("from") Instant from,
                                                    @RequestParam("to") Instant to) {
        Long companyId = CompanyContext.require();
        return ResponseEntity.ok(positionService.tripsInWindow(companyId, from, to));
    }

    @GetMapping("/trips/{id}")
    public ResponseEntity<TripResponse> trip(@PathVariable("id") Long id) {
        Long companyId = CompanyContext.require();
        return ResponseEntity.ok(positionService.trip(companyId, id));
    }

    @GetMapping("/trips/{id}/positions")
    public ResponseEntity<List<PositionResponse>> tripPositions(@PathVariable("id") Long id) {
        Long companyId = CompanyContext.require();
        return ResponseEntity.ok(positionService.positionsForTrip(companyId, id));
    }

    @GetMapping("/trips/{id}/passages")
    public ResponseEntity<List<PassageResponse>> tripPassages(@PathVariable("id") Long id) {
        Long companyId = CompanyContext.require();
        return ResponseEntity.ok(positionService.passagesForTrip(companyId, id));
    }
}
