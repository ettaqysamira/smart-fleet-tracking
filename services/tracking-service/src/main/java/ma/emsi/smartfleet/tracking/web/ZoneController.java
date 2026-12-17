package ma.emsi.smartfleet.tracking.web;

import ma.emsi.smartfleet.tracking.domain.Zone;
import ma.emsi.smartfleet.tracking.repository.ZoneRepository;
import ma.emsi.smartfleet.tracking.security.CompanyContext;
import ma.emsi.smartfleet.tracking.web.dto.ZoneRequest;
import ma.emsi.smartfleet.tracking.web.dto.ZoneResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

import static ma.emsi.smartfleet.tracking.security.AuthContext.requireAdminOrDispatcher;

/** Zones de geofencing (cercle / polygone), isolées par entreprise. */
@RestController
@RequestMapping("/api/v1/tracking/zones")
public class ZoneController {

    private final ZoneRepository zones;

    public ZoneController(ZoneRepository zones) {
        this.zones = zones;
    }

    @GetMapping
    public ResponseEntity<List<ZoneResponse>> list() {
        Long companyId = CompanyContext.require();
        List<ZoneResponse> result = zones.findByCompanyId(companyId).stream()
                .map(this::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<ZoneResponse> create(@RequestBody ZoneRequest req) {
        requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        String polygonWkt = null;
        if (req.polygonLats() != null && req.polygonLons() != null
                && req.polygonLats().size() == req.polygonLons().size() && !req.polygonLats().isEmpty()) {
            StringBuilder wkt = new StringBuilder("POLYGON((");
            for (int i = 0; i < req.polygonLats().size(); i++) {
                if (i > 0) wkt.append(',');
                wkt.append(req.polygonLons().get(i)).append(' ').append(req.polygonLats().get(i));
            }
            int lastIdx = req.polygonLats().size() - 1;
            if (!req.polygonLats().get(0).equals(req.polygonLats().get(lastIdx))
                    || !req.polygonLons().get(0).equals(req.polygonLons().get(lastIdx))) {
                wkt.append(',').append(req.polygonLons().get(0)).append(' ').append(req.polygonLats().get(0));
            }
            wkt.append("))");
            polygonWkt = wkt.toString();
        }
        Zone zone = new Zone(companyId, req.name(), req.type(), req.centerLat(), req.centerLon(),
                req.radiusM(), polygonWkt, req.minDwellMin());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(zones.save(zone)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        zones.findById(id).filter(z -> z.getCompanyId().equals(companyId))
                .orElseThrow(() -> new IllegalArgumentException("Zone introuvable"));
        zones.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private ZoneResponse toResponse(Zone z) {
        return new ZoneResponse(z.getId(), z.getName(), z.getType(), z.getCenterLat(),
                z.getCenterLon(), z.getRadiusM(), z.getPolygonWkt(), z.getMinDwellMin(), z.getCreatedAt());
    }
}
