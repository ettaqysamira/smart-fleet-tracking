package ma.emsi.smartfleet.tracking.web;

import jakarta.validation.Valid;
import ma.emsi.smartfleet.tracking.domain.Point;
import ma.emsi.smartfleet.tracking.exception.InvalidPositionException;
import ma.emsi.smartfleet.tracking.exception.NotFoundException;
import ma.emsi.smartfleet.tracking.repository.GeoPositionRepository;
import ma.emsi.smartfleet.tracking.repository.PointRepository;
import ma.emsi.smartfleet.tracking.security.CompanyContext;
import ma.emsi.smartfleet.tracking.web.dto.PointRequest;
import ma.emsi.smartfleet.tracking.web.dto.PointResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static ma.emsi.smartfleet.tracking.security.AuthContext.requireAdminOrDispatcher;

/** Points géographiques réutilisables (départ, arrivée, passages), isolés par entreprise. */
@RestController
@RequestMapping("/api/v1/tracking/points")
public class PointController {

    private final PointRepository points;
    private final GeoPositionRepository geoPositions;

    public PointController(PointRepository points, GeoPositionRepository geoPositions) {
        this.points = points;
        this.geoPositions = geoPositions;
    }

    @GetMapping
    public ResponseEntity<List<PointResponse>> list() {
        Long companyId = CompanyContext.require();
        List<PointResponse> result = points.findByCompanyIdOrderByNameAsc(companyId).stream()
                .map(PointController::toResponse)
                .toList();
        return ResponseEntity.ok(result);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<PointResponse> create(@RequestBody @Valid PointRequest req) {
        requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        String name = req.name().trim();
        if (points.existsByCompanyIdAndNameIgnoreCase(companyId, name)) {
            throw new InvalidPositionException("Point déjà existant : " + name);
        }
        Point saved = points.save(new Point(companyId, name, req.lat(), req.lon(), req.radiusM()));
        geoPositions.updatePointGeom(saved.getId(), saved.getLon(), saved.getLat());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(saved));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        Point point = points.findById(id)
                .filter(p -> p.getCompanyId().equals(companyId))
                .orElseThrow(() -> new NotFoundException("Point introuvable"));
        points.delete(point);
        return ResponseEntity.noContent().build();
    }

    private static PointResponse toResponse(Point p) {
        return new PointResponse(p.getId(), p.getName(), p.getLat(), p.getLon(), p.getRadiusM(), p.getCreatedAt());
    }
}
