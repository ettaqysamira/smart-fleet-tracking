package ma.emsi.smartfleet.fleet.web;

import ma.emsi.smartfleet.fleet.domain.VehicleStatus;
import ma.emsi.smartfleet.fleet.service.VehicleService;
import ma.emsi.smartfleet.fleet.web.dto.VehicleRequest;
import ma.emsi.smartfleet.fleet.web.dto.VehicleResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/fleet/vehicles")
@Validated
public class VehicleController {

    private final VehicleService service;

    public VehicleController(VehicleService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<VehicleResponse>> list(
            @RequestParam(value = "status", required = false) VehicleStatus status,
            @RequestParam(value = "q", required = false) String q) {
        return ResponseEntity.ok(service.list(status, q));
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleResponse> get(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PostMapping
    public ResponseEntity<VehicleResponse> create(@RequestBody @Validated VehicleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<VehicleResponse> update(@PathVariable("id") Long id,
                                                  @RequestBody @Validated VehicleRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<VehicleResponse> changeStatus(@PathVariable("id") Long id,
                                                        @RequestParam("status") VehicleStatus status) {
        return ResponseEntity.ok(service.changeStatus(id, status));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<Void> archive(@PathVariable("id") Long id) {
        service.archive(id);
        return ResponseEntity.noContent().build();
    }
}
